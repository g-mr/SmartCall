"""Qwen3-ASR 推理后端 SPI：把一句话 PCM 交给内网 Qwen3-ASR 服务转写为文本。

模型侧（Qwen3-ASR-1.7B，https://modelscope.cn/models/Qwen/Qwen3-ASR-1.7B）已在内网通过
**vLLM 的 OpenAI 兼容 HTTP 端点**提供服务，本后端只负责**调用**它、不负责部署或启动它。

请求走 ``POST {base_url}/chat/completions``，把整句音频作为一个多模态 ``audio_url`` 消息片段上送，
``stream=true`` 时上游以 **SSE** 逐 token 返回识别文本（``choices[0].delta.content``）。

⚠ 与 DashScope 云端 Qwen-ASR-Realtime 的**实时 WebSocket** 不同：开源 Qwen3-ASR 只提供
HTTP（含 SSE 流式），没有 Java SDK 期望的 ``OmniRealtimeConversation`` WebSocket 协议，
因此必须由本适配层完成「WebSocket ⇄ HTTP SSE」的协议转换。
"""

from __future__ import annotations

import abc
import asyncio
import json
import logging
import re
import time
from typing import Any, AsyncIterator, Dict, List, Optional

import httpx

from . import audio as audio_util
from .config import AdapterConfig

log = logging.getLogger("asr.backend")

# Qwen3-ASR 可能在识别文本前带上语种标记或富文本 token（如 "<|zh|>"、"<|asr|>"），下发前剔除
_RICH_TOKEN = re.compile(r"<\|[^|]{1,32}\|>")
# 形如 "zh" / "Chinese" / "en" 开头的裸语种前缀（无 <| |> 包裹时的兜底清理）
_LANG_PREFIX = re.compile(r"^\s*(?:zh|en|yue|chinese|english|cantonese)\s*[:：]?\s*", re.IGNORECASE)


class BackendError(RuntimeError):
    """推理后端调用失败（会话层据此下发 failed / error 事件）"""

    def __init__(self, message: str, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.status_code = status_code


class AsrBackend(abc.ABC):
    """转写后端接口（实现必须对 asyncio.CancelledError 友好，被取消时立即释放 HTTP 流）"""

    name = "abstract"

    @abc.abstractmethod
    def transcribe_stream(self, pcm: bytes, sample_rate: int, language: str = "",
                          corpus_text: str = "") -> AsyncIterator[str]:
        """流式转写：逐段 yield **新增**的识别文本增量（调用方负责累加）"""

    async def transcribe(self, pcm: bytes, sample_rate: int, language: str = "",
                         corpus_text: str = "") -> str:
        """整句转写：累加所有增量返回完整文本"""
        parts: List[str] = []
        async for delta in self.transcribe_stream(pcm, sample_rate, language, corpus_text):
            if delta:
                parts.append(delta)
        return "".join(parts).strip()

    async def health(self) -> bool:
        return True

    async def close(self) -> None:
        """释放连接池等资源"""


# ─────────────────────────── OpenAI 兼容 HTTP SSE 后端 ───────────────────────────


class OpenAiHttpAsrBackend(AsrBackend):
    """对接内网 Qwen3-ASR 的 vLLM OpenAI 兼容端点（``/v1/chat/completions``，SSE 流式）"""

    name = "openai_http"

    def __init__(self, cfg: AdapterConfig) -> None:
        self._backend = cfg.backend
        self._model_cfg = cfg.model
        base_url = self._backend.base_url.rstrip("/")
        endpoint = self._backend.endpoint
        self._url = base_url + (endpoint if endpoint.startswith("/") else "/" + endpoint)
        timeout = httpx.Timeout(self._backend.timeout_s, connect=self._backend.connect_timeout_s,
                                read=self._backend.timeout_s)
        limits = httpx.Limits(
            max_connections=max(self._backend.max_concurrent_requests * 2, 16),
            max_keepalive_connections=max(self._backend.max_concurrent_requests, 8),
            keepalive_expiry=60.0,
        )
        headers = {"Authorization": f"Bearer {self._backend.api_key or 'EMPTY'}",
                   "Content-Type": "application/json"}
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout, limits=limits, headers=headers)
        # 后端级并发闸门：保护 GPU，超出的转写请求在此排队而非打爆推理服务
        self._semaphore = asyncio.Semaphore(max(1, self._backend.max_concurrent_requests))
        log.info("[asr] Qwen3-ASR HTTP 后端就绪: url=%s, model=%s, stream=%s, 并发上限=%d",
                 self._url, self._model_cfg.default_model, self._backend.stream,
                 self._backend.max_concurrent_requests)

    # ── 音频入参构造 ──

    def _audio_part(self, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
        """按 ``backend.audio_input_style`` 构造用户音频消息片段。

        Qwen3-ASR vLLM 官方示例使用 ``audio_url`` + ``data:audio/wav;base64,`` 数据 URL；
        连阿里云百炼兼容模式则须用 ``dashscope`` 风格（``input_audio`` 且 data 带空 MIME 前缀）。
        """
        style = (self._backend.audio_input_style or "audio_url").lower()
        if style == "audio_url":
            return {"type": "audio_url",
                    "audio_url": {"url": audio_util.data_url(pcm, sample_rate, "wav")}}
        wav_b64 = audio_util.b64_encode(audio_util.wav_wrap(pcm, sample_rate))
        if style == "dashscope":
            return {"type": "input_audio", "input_audio": {"data": f"data:;base64,{wav_b64}", "format": "wav"}}
        return {"type": "input_audio", "input_audio": {"data": wav_b64, "format": "wav"}}

    def _build_payload(self, pcm: bytes, sample_rate: int, language: str, corpus_text: str) -> Dict[str, Any]:
        content: List[Dict[str, Any]] = [self._audio_part(pcm, sample_rate)]
        # 热词/语境偏置：Qwen3-ASR 支持在音频之外附加上下文文本以提升专有名词识别率。
        # 对应 DashScopeProperty.AsrOption.corpusText（Java 侧透传的 corpus）。
        hints: List[str] = []
        if corpus_text:
            hints.append(corpus_text)
        if hints:
            content.append({
                "type": "text",
                "text": "以下是可能出现的背景词/热词，仅供识别参考，请勿朗读或输出：" + " ".join(hints),
            })
        payload: Dict[str, Any] = {
            "model": self._model_cfg.default_model,
            "messages": [{"role": "user", "content": content}],
            "stream": bool(self._backend.stream),
            "temperature": self._backend.temperature,
            "max_tokens": self._backend.max_tokens,
        }
        if payload["stream"]:
            payload["stream_options"] = {"include_usage": False}
        # 语种强制（可选）：Qwen3-ASR 默认自动检测语种；如需强制，可在 backend.extra_body 里
        # 按内网部署约定追加（如 {"language": "Chinese"} 或 {"chat_template_kwargs": {...}}）。
        if self._backend.extra_body:
            payload.update(self._backend.extra_body)
        log.debug("[asr] 上游转写请求: model=%s, stream=%s, sample_rate=%d, pcm=%d字节, language=%r, corpus=%d字",
                  payload["model"], payload["stream"], sample_rate, len(pcm), language, len(corpus_text or ""))
        return payload

    # ── 流式转写 ──

    async def transcribe_stream(self, pcm: bytes, sample_rate: int, language: str = "",
                                corpus_text: str = "") -> AsyncIterator[str]:
        if not pcm:
            return
        payload = self._build_payload(pcm, sample_rate, language, corpus_text)
        started = time.perf_counter()
        text_len = 0
        async with self._semaphore:
            try:
                async with self._client.stream("POST", self._url, json=payload) as response:
                    if response.status_code != 200:
                        detail = (await response.aread()).decode("utf-8", errors="replace")[:1024]
                        raise BackendError(f"Qwen3-ASR 返回 {response.status_code}: {detail}", response.status_code)
                    if payload.get("stream"):
                        async for line in response.aiter_lines():
                            for delta in self._parse_sse_line(line):
                                text_len += len(delta)
                                yield delta
                    else:
                        # 非流式：一次性读取 JSON，产出单个增量
                        body = await response.aread()
                        for delta in self._parse_non_stream(body):
                            text_len += len(delta)
                            yield delta
            except httpx.HTTPError as exc:
                raise BackendError(f"Qwen3-ASR 通信失败: {exc}") from exc
        log.info("[asr] 单句转写完成: 耗时=%.0fms, 文本=%d字", (time.perf_counter() - started) * 1000, text_len)

    def _parse_sse_line(self, line: str) -> List[str]:
        if not line:
            return []
        text = line.strip()
        if not text.startswith("data:"):
            return []
        data = text[len("data:"):].strip()
        if not data or data == "[DONE]":
            return []
        try:
            obj = json.loads(data)
        except json.JSONDecodeError:
            log.debug("[asr] 忽略非法 SSE 数据帧: %.120s", data)
            return []
        return self._extract_text(obj)

    def _parse_non_stream(self, body: bytes) -> List[str]:
        try:
            obj = json.loads(body.decode("utf-8", errors="replace"))
        except json.JSONDecodeError:
            return []
        out: List[str] = []
        for choice in obj.get("choices") or []:
            if not isinstance(choice, dict):
                continue
            message = choice.get("message") or {}
            content = message.get("content") if isinstance(message, dict) else None
            cleaned = self._clean(content)
            if cleaned:
                out.append(cleaned)
        return out

    def _extract_text(self, obj: Dict[str, Any]) -> List[str]:
        """从 Chat Completions 流式 chunk 中抽取文本增量（Qwen3-ASR 输出在 choices[0].delta.content）"""
        out: List[str] = []
        for choice in obj.get("choices") or []:
            if not isinstance(choice, dict):
                continue
            delta = choice.get("delta") or choice.get("message") or {}
            if not isinstance(delta, dict):
                continue
            content = delta.get("content")
            if isinstance(content, str) and content:
                out.append(content)
            elif isinstance(content, list):
                for part in content:
                    if isinstance(part, dict) and isinstance(part.get("text"), str):
                        out.append(part["text"])
        return out

    def _clean(self, text: Optional[str]) -> str:
        """清洗整段文本（非流式路径用）：剔除语种标记与富文本 token"""
        if not text:
            return ""
        return clean_transcript(text, self._backend.strip_language_tag)

    # ── 生命周期 ──

    async def health(self) -> bool:
        try:
            resp = await self._client.get("/models", timeout=5.0)
            return resp.status_code in (200, 401, 404)
        except httpx.HTTPError as exc:
            log.warning("[asr] Qwen3-ASR 探活失败: %s", exc)
            return False

    async def close(self) -> None:
        await self._client.aclose()


# ─────────────────────────── Mock 后端（无 GPU 联调） ───────────────────────────


class MockAsrBackend(AsrBackend):
    """回环后端：不请求任何模型，按固定文本逐字模拟流式转写，用于验证 WebSocket 协议时序。"""

    name = "mock"

    def __init__(self, cfg: AdapterConfig) -> None:
        self._text = cfg.backend.mock_text or "你好。"
        self._first_token_ms = max(0, cfg.backend.mock_first_token_ms)

    async def transcribe_stream(self, pcm: bytes, sample_rate: int, language: str = "",
                                corpus_text: str = "") -> AsyncIterator[str]:
        if not pcm:
            return
        if self._first_token_ms:
            await asyncio.sleep(self._first_token_ms / 1000.0)
        for ch in self._text:
            yield ch
            await asyncio.sleep(0.02)

    async def health(self) -> bool:
        return True


def create_backend(cfg: AdapterConfig) -> AsrBackend:
    """按配置构建后端实例"""
    provider = (cfg.backend.provider or "openai_http").strip().lower()
    if provider in ("openai_http", "vllm", "qwen3_asr", "openai"):
        return OpenAiHttpAsrBackend(cfg)
    if provider in ("mock", "echo", "loopback"):
        return MockAsrBackend(cfg)
    raise ValueError(f"未知 ASR 后端 provider: {cfg.backend.provider}")


def clean_transcript(text: Optional[str], strip_language_tag: bool = True) -> str:
    """清洗识别文本：剔除富文本 token（``<|zh|>`` 等）与裸语种前缀。

    流式路径下增量可能把 ``<|zh|>`` 拆到多帧，故会话层在整句拼接完成后统一调用本函数兜底；
    单帧增量层面只做最轻量的富文本 token 过滤（见 ``strip_rich_tokens``）。
    """
    if not text:
        return ""
    cleaned = _RICH_TOKEN.sub("", text).strip()
    if strip_language_tag:
        cleaned = _LANG_PREFIX.sub("", cleaned).strip()
    return cleaned


def strip_rich_tokens(delta: str) -> str:
    """增量级富文本 token 过滤（不处理跨帧边界，整句清洗由 clean_transcript 兜底）"""
    if not delta or "<|" not in delta:
        return delta
    return _RICH_TOKEN.sub("", delta)
