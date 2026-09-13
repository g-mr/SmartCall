"""会话配置模型：解析 ``session.update`` 并渲染服务端会话对象。

字段命名沿用百炼 Omni V3 的扁平风格（``input_audio_format`` / ``output_audio_format``），
与 ``BailianRealtimeOmniV3Session.sessionUpdateJson()`` 下发的报文一一对应。
"""

from __future__ import annotations

import logging
from dataclasses import dataclass, field
from typing import Any, Dict, List, Optional

from ..config import ModelConfig, VadConfig
from . import events

log = logging.getLogger("v3ws.protocol")


@dataclass
class TurnDetection:
    """服务端 VAD 参数（客户端未下发时取适配层默认值）"""

    type: str = "server_vad"
    threshold: float = 0.5
    silence_duration_ms: int = 700
    prefix_padding_ms: int = 300
    interrupt_response: bool = True

    @classmethod
    def from_config(cls, vad: VadConfig) -> "TurnDetection":
        return cls(
            type="server_vad",
            threshold=vad.threshold,
            silence_duration_ms=vad.silence_duration_ms,
            prefix_padding_ms=vad.prefix_padding_ms,
            interrupt_response=vad.interrupt_response,
        )

    @classmethod
    def parse(cls, raw: Any, fallback: "TurnDetection") -> "TurnDetection":
        if not isinstance(raw, dict):
            return fallback
        return cls(
            type=str(raw.get("type") or fallback.type),
            threshold=_as_float(raw.get("threshold"), fallback.threshold),
            silence_duration_ms=_as_int(raw.get("silence_duration_ms"), fallback.silence_duration_ms),
            prefix_padding_ms=_as_int(raw.get("prefix_padding_ms"), fallback.prefix_padding_ms),
            interrupt_response=_as_bool(raw.get("interrupt_response"), fallback.interrupt_response),
        )

    def to_dict(self) -> Dict[str, Any]:
        return {
            "type": self.type,
            "threshold": self.threshold,
            "silence_duration_ms": self.silence_duration_ms,
            "prefix_padding_ms": self.prefix_padding_ms,
            "interrupt_response": self.interrupt_response,
        }


@dataclass
class SessionState:
    """单连接会话状态（协议视角）"""

    id: str
    model: str
    resolved_model: str
    voice: str = ""
    instructions: str = ""
    modalities: List[str] = field(default_factory=lambda: list(events.MODALITIES))
    input_audio_format: str = "pcm"
    output_audio_format: str = "pcm"
    input_sample_rate: int = 16000
    output_sample_rate: int = 24000
    turn_detection: TurnDetection = field(default_factory=TurnDetection)
    input_audio_transcription: Optional[Dict[str, Any]] = None
    tools: List[Dict[str, Any]] = field(default_factory=list)
    created_at: int = field(default_factory=events.now_ms)

    @classmethod
    def create(cls, model: Optional[str], model_cfg: ModelConfig, vad_cfg: VadConfig, voice: str = "") -> "SessionState":
        requested = model or model_cfg.default_model
        return cls(
            id=events.new_session_id(),
            model=requested,
            resolved_model=model_cfg.resolve(requested),
            voice=voice or model_cfg.voice,
            input_sample_rate=model_cfg.input_sample_rate,
            output_sample_rate=model_cfg.output_sample_rate,
            turn_detection=TurnDetection.from_config(vad_cfg),
        )

    def merge(self, raw: Optional[Dict[str, Any]], model_cfg: ModelConfig) -> None:
        """合并 ``session.update`` 的 session 体：只认协议已知字段，未知字段忽略"""
        if not isinstance(raw, dict):
            return
        if isinstance(raw.get("modalities"), list) and raw["modalities"]:
            self.modalities = [str(m) for m in raw["modalities"]]
        if raw.get("voice"):
            self.voice = str(raw["voice"])
        if raw.get("instructions") is not None:
            self.instructions = str(raw["instructions"])
        if raw.get("model"):
            self.model = str(raw["model"])
            self.resolved_model = model_cfg.resolve(self.model)
        self.input_audio_format = str(raw.get("input_audio_format") or self.input_audio_format)
        self.output_audio_format = str(raw.get("output_audio_format") or self.output_audio_format)
        self.turn_detection = TurnDetection.parse(raw.get("turn_detection"), self.turn_detection)
        if isinstance(raw.get("input_audio_transcription"), dict):
            self.input_audio_transcription = dict(raw["input_audio_transcription"])
        if isinstance(raw.get("tools"), list):
            # Java 侧 SkillRegistry 下发 OpenAI Realtime 扁平工具定义，原样保存
            self.tools = [t for t in raw["tools"] if isinstance(t, dict)]
        log.debug("[v3ws] session.update 已合并: model=%s, voice=%s, tools=%d, vad=%s",
                  self.model, self.voice, len(self.tools), self.turn_detection.to_dict())

    def to_dict(self) -> Dict[str, Any]:
        """渲染协议会话对象（session.created / session.updated 复用）"""
        data: Dict[str, Any] = {
            "id": self.id,
            "object": "realtime.session",
            "created_at": self.created_at // 1000,
            "model": self.model,
            "modalities": list(self.modalities),
            "instructions": self.instructions,
            "voice": self.voice,
            "input_audio_format": self.input_audio_format,
            "output_audio_format": self.output_audio_format,
            "input_sample_rate": self.input_sample_rate,
            "output_sample_rate": self.output_sample_rate,
            "turn_detection": self.turn_detection.to_dict(),
        }
        if self.input_audio_transcription is not None:
            data["input_audio_transcription"] = self.input_audio_transcription
        if self.tools:
            data["tools"] = list(self.tools)
        return data

    def wants_audio(self) -> bool:
        return "audio" in self.modalities

    def chat_tools(self) -> List[Dict[str, Any]]:
        """把 Realtime 扁平工具定义转换为 Chat Completions 嵌套结构"""
        return realtime_tools_to_chat(self.tools)


def realtime_tools_to_chat(tools: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
    """``{"type":"function","name":..,"description":..,"parameters":..}`` → ``{"type":"function","function":{...}}``"""
    converted: List[Dict[str, Any]] = []
    for tool in tools:
        if "function" in tool and isinstance(tool["function"], dict):
            converted.append({"type": "function", "function": dict(tool["function"])})
            continue
        name = tool.get("name")
        if not name:
            log.warning("[v3ws] 工具定义缺少 name, 已跳过: %s", tool)
            continue
        function: Dict[str, Any] = {"name": str(name)}
        if tool.get("description"):
            function["description"] = str(tool["description"])
        parameters = tool.get("parameters")
        function["parameters"] = parameters if isinstance(parameters, dict) else {"type": "object", "properties": {}}
        converted.append({"type": "function", "function": function})
    return converted


def _as_float(value: Any, default: float) -> float:
    try:
        return float(value) if value is not None else default
    except (TypeError, ValueError):
        return default


def _as_int(value: Any, default: int) -> int:
    try:
        return int(value) if value is not None else default
    except (TypeError, ValueError):
        return default


def _as_bool(value: Any, default: bool) -> bool:
    if value is None:
        return default
    if isinstance(value, bool):
        return value
    return str(value).strip().lower() in ("1", "true", "yes", "on")
