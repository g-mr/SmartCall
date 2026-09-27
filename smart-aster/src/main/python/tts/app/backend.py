"""Qwen3-TTS 推理后端 SPI：把一段文本交给内网 Qwen3-TTS 服务合成为 PCM 音频。

模型侧（Qwen3-TTS-12Hz-1.7B-CustomVoice，
https://modelscope.cn/models/Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice）已在内网通过
**vLLM-Omni 的 OpenAI 兼容 HTTP 端点**提供服务，本后端只负责**调用**它、不负责部署或启动它。

三种后端实现，覆盖不同内网部署形态：

* ``openai_speech``（生产首选）：``POST {base_url}/audio/speech``，``response_format=pcm``，
  上游返回**二进制裸 PCM**（Qwen3-TTS 固定 24kHz）。这是 vLLM-Omni Speech API 的标准形态；
  ⚠ 该 REST 端点"先合成完再整体返回"（官方 Limitations: No streaming），故本实现一次性读回
  整段音频，再由会话层切片成多个 ``response.audio.delta`` 下发——对电话侧的短播报足够实时。
* ``sse``：对接以 **HTTP SSE** 流式返回 **Base64 音频增量**的端点（DashScope 兼容模式、或
  自建 FastAPI 包装）。防御式多形态解析音频字段，边到边 yield。
* ``mock``：本地生成正弦音，无需 GPU / 模型即可验证 WebSocket 协议时序与 Java 侧联调。

⚠ 与 DashScope 云端 Qwen-TTS-Realtime 的**实时 WebSocket** 不同：开源 Qwen3-TTS 只提供
HTTP，没有 Java SDK 期望的 ``QwenTtsRealtime`` WebSocket 协议，因此必须由本适配层完成
「WebSocket ⇄ HTTP」的协议转换。
"""

from __future__ import annotations

import abc
import asyncio
import json
import logging
import time
from typing import Any, AsyncIterator, Dict, List, Optional

import httpx

from . import audio as audio_util
from .config import AdapterConfig

log = logging.getLogger("tts.backend")


class BackendError(RuntimeError):
    """推理后端调用失败（会话层据此下发 error 事件并结束本次响应）"""

    def __init__(self, message: str, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.status_code = status_code


def _transport_hint(exc: BaseException) -> str:
    """传输层异常的可操作排查提示。

    对明文 http:// 内网端点出现 SSL 握手错误（如 WRONG_VERSION_NUMBER），通常是环境代理
    （HTTP(S)_PROXY/ALL_PROXY）劫持或误填 https:// 所致；本适配层已置 trust_env=False 直连，
    若仍报此错，多为 BACKEND_URL 协议/端口填错，据此给出提示。
    """
    text = str(exc).lower()
    if "wrong_version_number" in text or "ssl" in text or "tls" in text:
        return (" | 排查：对明文 http:// 端点出现 TLS 握手错误，请确认 BACKEND_URL 用的是 http:// 而非 "
                "https://、端口指向的是 vLLM-Omni 推理服务，且 NO_PROXY 已包含该内网地址")
    return ""


class TtsBackend(abc.ABC):
    """合成后端接口（实现必须对 asyncio.CancelledError 友好，被取消时立即释放 HTTP 流）"""

    name = "abstract"

    def __init__(self, cfg: AdapterConfig) -> None:
        # 后端产出的 PCM 原生采样率（Qwen3-TTS 为 24000）；会话层据此重采样到 Java 请求的速率
        self.sample_rate = cfg.model.model_sample_rate or 24000

    @abc.abstractmethod
    def synthesize_stream(self, text: str, *, voice: str, speed: float, language: str,
                          instructions: str) -> AsyncIterator[bytes]:
        """流式合成：逐段 yield **裸 PCM16 单声道**音频块，采样率为 ``self.sample_rate``"""

    async def synthesize(self, text: str, *, voice: str, speed: float, language: str,
                         instructions: str) -> bytes:
        """整段合成：拼接所有增量返回完整 PCM"""
        parts: List[bytes] = []
        async for chunk in self.synthesize_stream(text, voice=voice, speed=speed,
                                                   language=language, instructions=instructions):
            if chunk:
                parts.append(chunk)
        return b"".join(parts)

    async def health(self) -> bool:
        return True

    async def close(self) -> None:
        """释放连接池等资源"""


# ─────────────────────────── vLLM-Omni OpenAI 兼容 REST 后端 ───────────────────────────


class OpenAiSpeechBackend(TtsBackend):
    """对接内网 Qwen3-TTS 的 vLLM-Omni ``/v1/audio/speech``（返回二进制音频，生产首选）"""

    name = "openai_speech"

    def __init__(self, cfg: AdapterConfig) -> None:
        super().__init__(cfg)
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
        # trust_env=False：内网推理端点为固定 http:// 地址，必须直连。
        # 若继承环境里的 HTTP(S)_PROXY/ALL_PROXY，httpx 会把内网请求强行走代理，
        # 对明文端点发起 TLS 握手从而抛 [SSL: WRONG_VERSION_NUMBER]，故显式关闭环境代理。
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout, limits=limits,
                                         headers=headers, trust_env=False)
        self._semaphore = asyncio.Semaphore(max(1, self._backend.max_concurrent_requests))
        log.info("[tts] Qwen3-TTS REST 后端就绪: url=%s, model=%s, response_format=%s, 原生采样率=%d, 并发上限=%d",
                 self._url, self._model_cfg.default_model, self._backend.response_format,
                 self.sample_rate, self._backend.max_concurrent_requests)

    def _build_payload(self, text: str, voice: str, speed: float, language: str, instructions: str) -> Dict[str, Any]:
        """构造 ``/v1/audio/speech`` 请求体（字段严格对齐 vLLM-Omni Speech API）。

        Qwen3-TTS 关键参数：
          * ``input``          待合成文本（必填）
          * ``voice``          内置音色名（CustomVoice 任务），如 Vivian / Ryan
          * ``response_format`` 固定 pcm，取裸流交由适配层重采样/切片（Java 框架层自行封 WAV 头）
          * ``speed``          语速(0.25~4.0)，由 Java 的 speechRate 映射而来
          * ``task_type``      CustomVoice / VoiceDesign / Base
          * ``language``       Auto / Chinese / English ...
          * ``instructions``   语音风格/情感指令（可选）
        """
        payload: Dict[str, Any] = {
            "model": self._model_cfg.default_model,
            "input": text,
            "voice": voice or self._model_cfg.default_voice,
            "response_format": self._backend.response_format or "pcm",
            "task_type": self._model_cfg.task_type or "CustomVoice",
            "language": language or self._model_cfg.language or "Auto",
            "max_new_tokens": self._backend.max_new_tokens,
        }
        if speed and speed > 0:
            payload["speed"] = speed
        instr = instructions or self._model_cfg.instructions
        if instr:
            payload["instructions"] = instr
        # 透传额外字段（如 Base 任务的 ref_audio/ref_text、x_vector_only_mode）
        if self._backend.extra_body:
            payload.update(self._backend.extra_body)
        return payload

    async def synthesize_stream(self, text: str, *, voice: str, speed: float, language: str,
                                instructions: str) -> AsyncIterator[bytes]:
        if not text or not text.strip():
            return
        payload = self._build_payload(text, voice, speed, language, instructions)
        started = time.perf_counter()
        async with self._semaphore:
            try:
                # REST 端点整体返回，一次性读回；单句音频通常 <1MB，内存压力可忽略
                response = await self._client.post(self._url, json=payload)
                if response.status_code != 200:
                    detail = response.text[:1024]
                    raise BackendError(f"Qwen3-TTS 返回 {response.status_code}: {detail}", response.status_code)
                body = response.content
            except httpx.HTTPError as exc:
                raise BackendError(f"Qwen3-TTS 通信失败: {exc}{_transport_hint(exc)}") from exc
        # 若上游无视 response_format=pcm 仍返回 WAV，剥离 RIFF 头得到裸 PCM
        pcm = audio_util.strip_wav_header(body)
        # 按 chunk 切片 yield（切片时长由会话层控制，这里按 64KB 粗切以便尽早开始下发）
        total = 0
        for chunk in audio_util.iter_chunks(pcm, 64 * 1024):
            total += len(chunk)
            yield chunk
        log.info("[tts] REST 合成完成: 文本=%d字, 耗时=%.0fms, 音频=%.0fms/%d字节",
                 len(text), (time.perf_counter() - started) * 1000,
                 audio_util.duration_ms(pcm, self.sample_rate), total)

    async def health(self) -> bool:
        try:
            # /v1/audio/voices 是 Qwen3-TTS 的音色列表端点，探活用它最贴切
            resp = await self._client.get("/audio/voices", timeout=5.0)
            return resp.status_code in (200, 401, 404)
        except httpx.HTTPError as exc:
            log.warning("[tts] Qwen3-TTS 探活失败: %s", exc)
            return False

    async def close(self) -> None:
        await self._client.aclose()


# ─────────────────────────── HTTP SSE 流式后端 ───────────────────────────


class SseTtsBackend(TtsBackend):
    """对接以 HTTP SSE 流式返回 Base64 音频增量的端点。

    适用于：DashScope 兼容的 HTTP 流式合成端点、或自建的 FastAPI/网关包装（把 Qwen3-TTS
    的整段音频切成 SSE ``data:`` 帧、每帧携带 Base64 PCM 增量）。请求体沿用 OpenAI Speech
    约定并附 ``stream=true``；音频字段按多种常见形态防御式解析（见 ``_extract_audio_b64``）。
    """

    name = "sse"

    def __init__(self, cfg: AdapterConfig) -> None:
        super().__init__(cfg)
        self._backend = cfg.backend
        self._model_cfg = cfg.model
        base_url = self._backend.base_url.rstrip("/")
        endpoint = self._backend.endpoint
        self._url = base_url + (endpoint if endpoint.startswith("/") else "/" + endpoint)
        timeout = httpx.Timeout(self._backend.timeout_s, connect=self._backend.connect_timeout_s,
                                read=self._backend.timeout_s)
        headers = {"Authorization": f"Bearer {self._backend.api_key or 'EMPTY'}",
                   "Content-Type": "application/json", "Accept": "text/event-stream"}
        # trust_env=False：同 REST 后端，内网固定端点必须直连，避免环境代理劫持导致 TLS/握手错误。
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout, headers=headers,
                                         trust_env=False)
        self._semaphore = asyncio.Semaphore(max(1, self._backend.max_concurrent_requests))
        log.info("[tts] Qwen3-TTS SSE 后端就绪: url=%s, model=%s, 原生采样率=%d",
                 self._url, self._model_cfg.default_model, self.sample_rate)

    def _build_payload(self, text: str, voice: str, speed: float, language: str, instructions: str) -> Dict[str, Any]:
        payload: Dict[str, Any] = {
            "model": self._model_cfg.default_model,
            "input": text,
            "voice": voice or self._model_cfg.default_voice,
            "response_format": self._backend.response_format or "pcm",
            "task_type": self._model_cfg.task_type or "CustomVoice",
            "language": language or self._model_cfg.language or "Auto",
            "stream": True,
        }
        if speed and speed > 0:
            payload["speed"] = speed
        instr = instructions or self._model_cfg.instructions
        if instr:
            payload["instructions"] = instr
        if self._backend.extra_body:
            payload.update(self._backend.extra_body)
        return payload

    async def synthesize_stream(self, text: str, *, voice: str, speed: float, language: str,
                                instructions: str) -> AsyncIterator[bytes]:
        if not text or not text.strip():
            return
        payload = self._build_payload(text, voice, speed, language, instructions)
        started = time.perf_counter()
        total = 0
        async with self._semaphore:
            try:
                async with self._client.stream("POST", self._url, json=payload) as response:
                    if response.status_code != 200:
                        detail = (await response.aread()).decode("utf-8", errors="replace")[:1024]
                        raise BackendError(f"Qwen3-TTS(SSE) 返回 {response.status_code}: {detail}",
                                           response.status_code)
                    async for line in response.aiter_lines():
                        for pcm in self._parse_sse_line(line):
                            total += len(pcm)
                            yield pcm
            except httpx.HTTPError as exc:
                raise BackendError(f"Qwen3-TTS(SSE) 通信失败: {exc}{_transport_hint(exc)}") from exc
        log.info("[tts] SSE 合成完成: 文本=%d字, 耗时=%.0fms, 音频=%.0fms/%d字节",
                 len(text), (time.perf_counter() - started) * 1000,
                 total * 1000.0 / (audio_util.SAMPLE_WIDTH * self.sample_rate), total)

    def _parse_sse_line(self, line: str) -> List[bytes]:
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
            # 有些实现直接把裸 Base64 放在 data: 后（无 JSON 包裹）
            pcm = audio_util.b64_decode(data)
            return [audio_util.strip_wav_header(pcm)] if pcm else []
        b64 = self._extract_audio_b64(obj)
        if not b64:
            return []
        pcm = audio_util.b64_decode(b64)
        return [audio_util.strip_wav_header(pcm)] if pcm else []

    def _extract_audio_b64(self, obj: Dict[str, Any]) -> Optional[str]:
        """从 SSE JSON 帧中防御式提取 Base64 音频增量（兼容多种端点形态）。

        依次尝试：配置指定字段 → ``delta`` → ``audio.data`` → ``output.audio.data`` →
        ``choices[0].delta.audio.data`` → ``choices[0].delta.content``（纯 Base64 音频载体）。
        """
        primary = (self._backend.sse_audio_field or "delta").strip()
        candidates: List[Any] = []
        if primary:
            candidates.append(obj.get(primary))
        candidates.append(obj.get("delta"))
        audio = obj.get("audio")
        if isinstance(audio, dict):
            candidates.append(audio.get("data"))
        elif isinstance(audio, str):
            candidates.append(audio)
        output = obj.get("output")
        if isinstance(output, dict):
            out_audio = output.get("audio")
            if isinstance(out_audio, dict):
                candidates.append(out_audio.get("data"))
        for choice in obj.get("choices") or []:
            if not isinstance(choice, dict):
                continue
            delta = choice.get("delta") or choice.get("message") or {}
            if not isinstance(delta, dict):
                continue
            d_audio = delta.get("audio")
            if isinstance(d_audio, dict):
                candidates.append(d_audio.get("data"))
            elif isinstance(d_audio, str):
                candidates.append(d_audio)
            content = delta.get("content")
            if isinstance(content, str):
                candidates.append(content)
        for cand in candidates:
            if isinstance(cand, str) and cand:
                return cand
        return None

    async def health(self) -> bool:
        try:
            resp = await self._client.get("/audio/voices", timeout=5.0)
            return resp.status_code in (200, 401, 404)
        except httpx.HTTPError as exc:
            log.warning("[tts] Qwen3-TTS(SSE) 探活失败: %s", exc)
            return False

    async def close(self) -> None:
        await self._client.aclose()


# ─────────────────────────── Mock 后端（无 GPU 联调） ───────────────────────────


class MockTtsBackend(TtsBackend):
    """回环后端：不请求任何模型，按文本长度生成正弦音，用于验证 WebSocket 协议时序。

    产出的 PCM 采样率同为 ``model_sample_rate``（默认 24000），以便完整走通会话层的
    「重采样 → 切片 → Base64 delta」链路，与真实后端行为一致。
    """

    name = "mock"

    def __init__(self, cfg: AdapterConfig) -> None:
        super().__init__(cfg)
        self._freq = max(40.0, float(cfg.backend.mock_tone_hz or 440))
        self._realtime_factor = max(0.0, float(cfg.backend.mock_realtime_factor or 0.0))
        log.info("[tts] Mock 后端就绪: tone=%.0fHz, 原生采样率=%d", self._freq, self.sample_rate)

    async def synthesize_stream(self, text: str, *, voice: str, speed: float, language: str,
                                instructions: str) -> AsyncIterator[bytes]:
        text = (text or "").strip()
        if not text:
            return
        # 语速越快，同样文本对应的音频越短
        rate_scale = 1.0 / speed if speed and speed > 0 else 1.0
        for per_ms in audio_util.chunks_for_text(text):
            dur = max(40, int(per_ms * rate_scale))
            if self._realtime_factor > 0:
                await asyncio.sleep(dur / 1000.0 * self._realtime_factor)
            yield audio_util.gen_tone(self.sample_rate, dur, freq=self._freq)

    async def health(self) -> bool:
        return True


def create_backend(cfg: AdapterConfig) -> TtsBackend:
    """按配置构建后端实例"""
    provider = (cfg.backend.provider or "openai_speech").strip().lower()
    if provider in ("openai_speech", "vllm", "vllm_omni", "qwen3_tts", "rest", "speech"):
        return OpenAiSpeechBackend(cfg)
    if provider in ("sse", "http_sse", "dashscope", "stream"):
        return SseTtsBackend(cfg)
    if provider in ("mock", "echo", "loopback", "tone"):
        return MockTtsBackend(cfg)
    raise ValueError(f"未知 TTS 后端 provider: {cfg.backend.provider}")
