"""后端抽象：一轮生成请求 / 流式产出块 / 后端接口。

一轮生成（turn）= 一次 ``response.*`` 生命周期。后端只负责"给定 messages 流式产出
文本、音频、工具调用"，所有协议事件封装、状态机与打断处理都在会话层完成，
因此后端实现无需理解百炼 Omni 协议。
"""

from __future__ import annotations

import abc
import logging
from dataclasses import dataclass, field
from typing import Any, AsyncIterator, Dict, List, Optional

from ..config import AdapterConfig

log = logging.getLogger("v3ws.backend")

# 产出块类型
KIND_TEXT = "text"
KIND_AUDIO = "audio"
KIND_TOOL_ARGS = "tool_args"
KIND_USAGE = "usage"
KIND_FINISH = "finish"


@dataclass
class TurnRequest:
    """一轮生成请求"""

    request_id: str
    model: str
    messages: List[Dict[str, Any]]
    tools: List[Dict[str, Any]] = field(default_factory=list)
    voice: str = ""
    wants_audio: bool = True
    # 本轮用户语音的 ASR 转写（可为空）。不进入模型输入，仅用于日志诊断与后端自测分支
    user_transcript: str = ""
    # 会话级生成参数覆盖（为空则用后端默认值）
    temperature: Optional[float] = None
    top_p: Optional[float] = None
    max_tokens: Optional[int] = None

    @property
    def last_user_text(self) -> str:
        """末条用户消息的纯文本（mock 后端触发工具调用、日志诊断用）"""
        for message in reversed(self.messages):
            if message.get("role") != "user":
                continue
            content = message.get("content")
            if isinstance(content, str):
                return content
            if isinstance(content, list):
                texts = [p.get("text", "") for p in content if isinstance(p, dict) and p.get("type") == "text"]
                if texts:
                    return "\n".join(t for t in texts if t)
        return ""


@dataclass
class TurnChunk:
    """后端流式产出块（增量语义）"""

    kind: str
    text: str = ""
    audio: bytes = b""
    # 后端音频采样率，0 表示未知（由会话层按模型配置处理）
    sample_rate: int = 0
    # 工具调用增量：Chat Completions 的 tool_calls 数组下标
    tool_index: int = 0
    call_id: str = ""
    name: str = ""
    arguments_delta: str = ""
    finish_reason: Optional[str] = None
    usage: Optional[Dict[str, Any]] = None


class OmniBackend(abc.ABC):
    """推理后端接口"""

    name = "abstract"

    @abc.abstractmethod
    def stream_turn(self, request: TurnRequest) -> AsyncIterator[TurnChunk]:
        """流式执行一轮生成

        实现必须对 ``asyncio.CancelledError`` 友好：被取消时立即释放底层 HTTP 流，
        使推理侧（vLLM）感知客户端断开并中止生成，这是打断（Barge-in）省电与降延迟的关键。
        """

    async def transcribe(self, pcm: bytes, sample_rate: int, language: str = "zh") -> str:
        """用同一模型做用户语音转写（``asr.provider=omni`` 时使用），默认不支持"""
        raise NotImplementedError(f"后端 {self.name} 不支持复用为 ASR")

    async def close(self) -> None:
        """释放连接池等资源"""

    async def health(self) -> bool:
        """探活（服务端 /healthz 聚合展示）"""
        return True


def audio_content_part(style: str, pcm: bytes, sample_rate: int) -> Dict[str, Any]:
    """构造用户音频消息片段（三种上游约定，按 ``backend.audio_input_style`` 选择）

    ``audio_url``（默认，自部署 vLLM-Omni）：``{"type":"audio_url","audio_url":{"url":"data:audio/wav;base64,.."}}``；
    ``input_audio``（OpenAI 原生）：``{"type":"input_audio","input_audio":{"data":<裸 wav-base64>,"format":"wav"}}``；
    ``dashscope``（阿里云百炼兼容模式）：``{"type":"input_audio","input_audio":{"data":"data:;base64,<wav-base64>","format":"wav"}}``——
        百炼不接受 ``audio_url``（否则 400 ``Invalid value: audio_url``），且 ``data`` 必须带**空 MIME** 的 ``data:;base64,`` 前缀。
    """
    from .. import audio as audio_util

    normalized = (style or "input_audio").lower()
    if normalized == "audio_url":
        return {"type": "audio_url", "audio_url": {"url": audio_util.data_url(pcm, sample_rate, "wav")}}
    wav_b64 = audio_util.b64_encode(audio_util.wav_wrap(pcm, sample_rate))
    if normalized == "dashscope":
        return {"type": "input_audio", "input_audio": {"data": f"data:;base64,{wav_b64}", "format": "wav"}}
    return {"type": "input_audio", "input_audio": {"data": wav_b64, "format": "wav"}}


def create_backend(cfg: AdapterConfig) -> OmniBackend:
    """按配置构建后端实例"""
    provider = (cfg.backend.provider or "openai_http").strip().lower()
    if provider in ("openai_http", "vllm", "vllm_omni", "openai"):
        from .openai_http import OpenAiHttpBackend

        return OpenAiHttpBackend(cfg)
    if provider in ("mock", "echo", "loopback"):
        from .mock import MockBackend

        return MockBackend(cfg)
    raise ValueError(f"未知推理后端 provider: {cfg.backend.provider}")
