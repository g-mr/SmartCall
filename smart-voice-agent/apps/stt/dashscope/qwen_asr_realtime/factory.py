"""Construct the Qwen-ASR-Realtime adapter from a per-call snapshot."""

from typing import Literal
from urllib.parse import urlsplit

from pydantic import BaseModel, ConfigDict, Field, ValidationError

from ... import PHONE_SENTENCE_SILENCE_MS
from ....provider_factory import STTFactory
from ....session_contract import ApiKeyAuth, ModelConfig
from .stt import QwenASRSTT


class _TurnDetection(BaseModel):
    model_config = ConfigDict(strict=True, extra="forbid")
    type: Literal["server_vad"] = "server_vad"
    threshold: float | None = Field(default=None, ge=-1, le=1, allow_inf_nan=False)
    silence_duration_ms: int | None = Field(default=None, ge=200, le=6000)


class _Params(BaseModel):
    model_config = ConfigDict(strict=True, extra="forbid")
    sample_rate: Literal[8000, 16000] = 8000
    language: str | None = Field(default=None, min_length=1)
    turn_detection: _TurnDetection = Field(default_factory=_TurnDetection)


class QwenASRSTTFactory(STTFactory):
    def _params(self, cfg: ModelConfig) -> _Params:
        try:
            params = _Params.model_validate(cfg.params)
        except ValidationError:
            raise self._error(cfg, "invalid_params:qwen_asr_realtime") from None
        languages = {
            "zh", "yue", "en", "ja", "de", "ko", "ru", "fr", "pt", "ar", "it", "es",
            "hi", "id", "th", "tr", "uk", "vi", "cs", "da", "fil", "fi", "is", "ms",
            "no", "pl", "sv",
        }
        if params.language is not None and params.language not in languages:
            raise self._error(cfg, "unsupported_language")
        return params

    def validate(self, cfg, audio) -> None:
        if not isinstance(cfg.auth, ApiKeyAuth):
            raise self._error(cfg, "auth_type_unsupported:api_key")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg, supported={8000, 16000})
        if urlsplit(cfg.endpoint).scheme not in ("ws", "wss"):
            raise self._error(cfg, "websocket_endpoint_required")
        self._params(cfg)

    async def create(self, cfg, resources, audio) -> QwenASRSTT:
        params = self._params(cfg)
        return QwenASRSTT(
            model=cfg.model, ws_url=cfg.endpoint,
            api_key=cfg.auth.api_key.get_secret_value(),
            sample_rate=params.sample_rate, language=params.language,
            turn_detection={
                "silence_duration_ms": PHONE_SENTENCE_SILENCE_MS,
                **params.turn_detection.model_dump(exclude_none=True),
            },
        )

    async def prewarm(self, component: QwenASRSTT) -> None:
        await component.wait_ready()
