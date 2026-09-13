"""OpenAI 兼容 HTTP 后端：把一轮生成请求发给内网已部署的 Omni 推理服务。

模型侧（Qwen3-Omni）已在内网通过 OpenAI 兼容 HTTP 端点提供服务，本后端只负责**调用**它、
不负责部署或启动它。请求走 ``POST {base_url}/chat/completions``，``modalities=["text","audio"]``
时返回文本增量与 Base64 音频增量；``tools`` 走标准 Chat Completions Function Calling。

音频响应结构在不同框架/版本间存在差异，本实现按多种常见形态防御式解析：
``delta.audio.data`` / ``delta.audio``(字符串) / ``message.audio.data`` / 顶层 ``audio``，
并优先采用响应中携带的 ``sample_rate_hz``。

⚠ Omni 的多模态返回常把文本与音频拆成**两个 choice**（``choices[0]`` 为文本、
``choices[1]`` 为音频），因此解析必须遍历全部 choice 而非只取第一个；同时音频对象自带的
``transcript`` 与文本 choice 内容重复，按「先到的文本载体胜出」去重，否则转写会翻倍。
"""

from __future__ import annotations

import asyncio
import json
import logging
import time
from typing import Any, AsyncIterator, Dict, List, Optional

import httpx

from .. import audio as audio_util
from ..config import AdapterConfig
from .base import KIND_AUDIO, KIND_FINISH, KIND_TEXT, KIND_TOOL_ARGS, KIND_USAGE, OmniBackend, TurnChunk, TurnRequest

log = logging.getLogger("v3ws.backend.openai")


class _StreamState:
    """单次流式请求的解析上下文

    后端实例被全部会话共享，任何跨 SSE 帧的状态都必须挂在请求级对象上，
    不能放进 ``self``，否则并发轮次之间会互相污染。
    """

    __slots__ = ("text_len", "text_source", "tool_calls", "finish_reason")

    def __init__(self) -> None:
        self.text_len = 0        # 已产出的文本字数（日志用）
        self.text_source = ""    # 胜出的文本载体: content / transcript，另一种一律丢弃
        self.tool_calls = 0      # 携带 call_id 的增量数（每个工具调用只在首帧带 id）
        self.finish_reason = ""  # 多 choice 场景下只取首个终因，避免被后到的 choice 覆盖


class BackendError(RuntimeError):
    """推理后端调用失败（会话层据此下发 error 事件并以 failed 收尾响应）"""

    def __init__(self, message: str, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.status_code = status_code


class OpenAiHttpBackend(OmniBackend):
    """OpenAI 兼容 Chat Completions 流式后端"""

    name = "openai_http"

    def __init__(self, cfg: AdapterConfig) -> None:
        self._backend = cfg.backend
        self._model_cfg = cfg.model
        base_url = self._backend.base_url.rstrip("/")
        self._url = base_url + (self._backend.endpoint if self._backend.endpoint.startswith("/") else "/" + self._backend.endpoint)
        timeout = httpx.Timeout(self._backend.timeout_s, connect=self._backend.connect_timeout_s, read=self._backend.timeout_s)
        limits = httpx.Limits(
            max_connections=max(self._backend.max_concurrent_requests * 2, 16),
            max_keepalive_connections=max(self._backend.max_concurrent_requests, 8),
            keepalive_expiry=60.0,
        )
        headers = {"Authorization": f"Bearer {self._backend.api_key or 'EMPTY'}", "Content-Type": "application/json"}
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout, limits=limits, headers=headers)
        # 后端级并发闸门：保护 GPU，超出的会话请求在此排队而非打爆推理服务
        self._semaphore = asyncio.Semaphore(max(1, self._backend.max_concurrent_requests))
        log.info("[v3ws] OpenAI 兼容后端就绪: url=%s, model=%s, 并发上限=%d",
                 self._url, self._model_cfg.default_model, self._backend.max_concurrent_requests)

    # ─────────────────────────── 流式生成 ───────────────────────────

    async def stream_turn(self, request: TurnRequest) -> AsyncIterator[TurnChunk]:
        payload = self._build_payload(request, stream=True)
        started = time.perf_counter()
        first_audio_at: Optional[float] = None
        audio_bytes = 0
        state = _StreamState()
        async with self._semaphore:
            try:
                async with self._client.stream("POST", self._url, json=payload) as response:
                    if response.status_code != 200:
                        detail = (await response.aread()).decode("utf-8", errors="replace")[:1024]
                        raise BackendError(f"推理服务返回 {response.status_code}: {detail}", response.status_code)
                    async for line in response.aiter_lines():
                        for chunk in self._parse_sse_line(line, state):
                            if chunk.kind == KIND_AUDIO:
                                if first_audio_at is None:
                                    first_audio_at = time.perf_counter()
                                audio_bytes += len(chunk.audio)
                            yield chunk
            except httpx.HTTPError as exc:
                raise BackendError(f"推理服务通信失败: {exc}") from exc
        elapsed = time.perf_counter() - started
        audio_ms = audio_util.bytes_to_ms(audio_bytes, self._model_cfg.output_sample_rate)
        ttfp = f"{(first_audio_at - started) * 1000:.0f}ms" if first_audio_at else "无"
        log.info(
            "[v3ws] 轮次生成完成: reqId=%s, 耗时=%.0fms, 首音频=%s, 音频=%d字节(≈%.0fms), 文本=%d字, 工具调用=%d",
            request.request_id, elapsed * 1000, ttfp, audio_bytes, audio_ms, state.text_len, state.tool_calls,
        )

    def _build_payload(self, request: TurnRequest, stream: bool) -> Dict[str, Any]:
        cfg = self._backend
        modalities: List[str] = ["text", "audio"] if request.wants_audio else ["text"]
        payload: Dict[str, Any] = {
            "model": request.model,
            "messages": request.messages,
            "modalities": modalities,
            "stream": stream,
            "temperature": request.temperature if request.temperature is not None else cfg.temperature,
            "top_p": request.top_p if request.top_p is not None else cfg.top_p,
            "max_tokens": request.max_tokens or cfg.max_tokens,
        }
        if stream:
            payload["stream_options"] = {"include_usage": True}
        if cfg.repetition_penalty and cfg.repetition_penalty != 1.0:
            payload["repetition_penalty"] = cfg.repetition_penalty
        if cfg.seed is not None:
            payload["seed"] = cfg.seed
        if request.wants_audio and cfg.audio_param:
            payload["audio"] = {"voice": request.voice or self._model_cfg.voice, "format": cfg.audio_format}
        if request.tools:
            payload["tools"] = request.tools
            payload["tool_choice"] = "auto"
        if cfg.extra_body:
            # 显式透传的额外字段优先级最高（可覆盖上面任何键）
            payload.update(cfg.extra_body)
        return payload

    # ─────────────────────────── SSE 解析 ───────────────────────────

    def _parse_sse_line(self, line: str, state: _StreamState) -> List[TurnChunk]:
        if not line:
            return []
        text = line.strip()
        if not text.startswith("data:"):
            return []
        data = text[len("data:") :].strip()
        if not data or data == "[DONE]":
            return []
        try:
            obj = json.loads(data)
        except json.JSONDecodeError:
            log.debug("[v3ws] 忽略非法 SSE 数据帧: %.120s", data)
            return []
        return self._parse_chunk(obj, state)

    def _parse_chunk(self, obj: Dict[str, Any], state: _StreamState) -> List[TurnChunk]:
        """解析一个 SSE 对象；``choices`` 必须全量遍历（vLLM-Omni 把音频放在第二个 choice）"""
        out: List[TurnChunk] = []
        choices = obj.get("choices") or []
        for choice in choices:
            if not isinstance(choice, dict):
                continue
            # 流式为 delta、非流式为 message
            delta = choice.get("delta") or choice.get("message") or {}
            if not isinstance(delta, dict):
                continue

            # 1) 文本增量
            content = delta.get("content")
            if isinstance(content, str):
                self._push_text(out, content, "content", state)
            elif isinstance(content, list):
                # 多模态分片形态：[{"type":"text","text":"..."}]
                for part in content:
                    if isinstance(part, dict) and isinstance(part.get("text"), str):
                        self._push_text(out, part["text"], "content", state)

            # 2) 音频增量（逐 choice 解析）
            extracted = self._pick_audio([delta.get("audio"), delta.get("output_audio")], None)
            if extracted is not None:
                out.extend(self._audio_chunks(extracted, state))

            # 3) 工具调用增量
            for tool_call in delta.get("tool_calls") or []:
                if not isinstance(tool_call, dict):
                    continue
                function = tool_call.get("function") or {}
                index = tool_call.get("index")
                call_id = str(tool_call.get("id") or "")
                if call_id:
                    state.tool_calls += 1
                out.append(
                    TurnChunk(
                        kind=KIND_TOOL_ARGS,
                        tool_index=int(index) if isinstance(index, int) else 0,
                        call_id=call_id,
                        name=str(function.get("name") or ""),
                        arguments_delta=str(function.get("arguments") or ""),
                    )
                )

            # 4) 结束原因：多个 choice 各自带终因，只认首个，避免后到的覆盖前一个
            reason = choice.get("finish_reason")
            if reason and not state.finish_reason:
                state.finish_reason = str(reason)
                out.append(TurnChunk(kind=KIND_FINISH, finish_reason=state.finish_reason))

        # 5) 顶层 audio 兜底：部分框架不走 choices；已拿到音频时不重复计入
        if not any(c.kind == KIND_AUDIO for c in out):
            extracted = self._pick_audio([obj.get("audio"), obj.get("output_audio")], obj)
            if extracted is not None:
                out.extend(self._audio_chunks(extracted, state))
        if obj.get("usage"):
            out.append(TurnChunk(kind=KIND_USAGE, usage=dict(obj["usage"])))
        return out

    @staticmethod
    def _push_text(out: List[TurnChunk], text: str, source: str, state: _StreamState) -> None:
        """文本增量去重：``content`` 与 ``audio.transcript`` 是同一段文本的两种载体，只认先到的那种"""
        if not text:
            return
        if state.text_source and state.text_source != source:
            return
        state.text_source = source
        state.text_len += len(text)
        out.append(TurnChunk(kind=KIND_TEXT, text=text))

    def _audio_chunks(self, extracted, state: _StreamState) -> List[TurnChunk]:  # noqa: ANN001
        raw_b64, transcript, declared_rate = extracted
        out: List[TurnChunk] = []
        payload = audio_util.b64_decode(raw_b64)
        if payload:
            # 后端回的可能不是裸 PCM 而是完整 WAV（RIFF 容器），
            # 必须剥掉 RIFF 头并以其 fmt 块里的真实采样率为准
            pcm, wav_rate = audio_util.wav_unwrap(payload)
            if pcm:
                out.append(TurnChunk(kind=KIND_AUDIO, audio=pcm, sample_rate=wav_rate or declared_rate))
        self._push_text(out, transcript, "transcript", state)
        return out

    def _pick_audio(self, candidates: List[Any], obj: Optional[Dict[str, Any]]):
        """从多种响应形态中抽取音频：返回 ``(base64, transcript, sample_rate)`` 或 None"""
        for candidate in candidates:
            if isinstance(candidate, str) and candidate:
                return candidate, "", self._model_cfg.output_sample_rate
            if isinstance(candidate, dict):
                raw = candidate.get("data") or candidate.get("audio") or candidate.get("base64")
                if isinstance(raw, str) and raw:
                    sample_rate = (
                        candidate.get("sample_rate_hz")
                        or candidate.get("sample_rate")
                        or (obj.get("sample_rate_hz") if obj else None)
                        or self._model_cfg.output_sample_rate
                    )
                    return raw, str(candidate.get("transcript") or ""), int(sample_rate)
        return None

    # ─────────────────────────── 复用模型做 ASR ───────────────────────────

    async def transcribe(self, pcm: bytes, sample_rate: int, language: str = "zh") -> str:
        """``asr.provider=omni``：让 Omni 模型只做转写（额外一次纯文本生成，复用端对端 ASR 能力）"""
        if not pcm:
            return ""
        content = [self._audio_part(pcm, sample_rate), {"type": "text", "text": "请把这段用户语音逐字转写为文本，只输出转写结果，不要翻译、不要解释。"}]
        payload = self._build_payload(
            TurnRequest(request_id="asr", model=self._model_cfg.default_model, messages=[{"role": "user", "content": content}], wants_audio=False),
            stream=False,
        )
        payload["max_tokens"] = 512
        try:
            resp = await self._client.post(self._url, json=payload)
        except httpx.HTTPError as exc:
            raise BackendError(f"ASR 请求失败: {exc}") from exc
        if resp.status_code != 200:
            raise BackendError(f"ASR 返回 {resp.status_code}: {resp.text[:512]}", resp.status_code)
        data = resp.json()
        choices = data.get("choices") or [{}]
        message = choices[0].get("message") or {}
        content_out = message.get("content")
        if isinstance(content_out, list):
            content_out = "".join(p.get("text", "") for p in content_out if isinstance(p, dict))
        return str(content_out or "").strip()

    # ─────────────────────────── 音频入参构造 ───────────────────────────

    def audio_content_part(self, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
        """按配置风格构造用户音频消息片段（会话层组装 messages 时调用）"""
        return self._audio_part(pcm, sample_rate)

    def _audio_part(self, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
        style = (self._backend.audio_input_style or "input_audio").lower()
        if style == "audio_url":
            return {"type": "audio_url", "audio_url": {"url": audio_util.data_url(pcm, sample_rate, "wav")}}
        return {
            "type": "input_audio",
            "input_audio": {"data": audio_util.b64_encode(audio_util.wav_wrap(pcm, sample_rate)), "format": "wav"},
        }

    # ─────────────────────────── 生命周期 ───────────────────────────

    async def health(self) -> bool:
        try:
            resp = await self._client.get("/models", timeout=5.0)
            return resp.status_code in (200, 401, 404)
        except httpx.HTTPError as exc:
            log.warning("[v3ws] 推理服务探活失败: %s", exc)
            return False

    async def close(self) -> None:
        await self._client.aclose()
