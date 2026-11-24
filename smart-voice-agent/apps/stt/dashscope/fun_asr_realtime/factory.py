"""FunASRSTTFactory: provider-specific construction and prewarm."""

from __future__ import annotations

from typing import TYPE_CHECKING
from urllib.parse import urlsplit

from ... import PHONE_SENTENCE_SILENCE_MS
from .stt import FunASRSTT
from ....provider_factory import STTFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig, NoAuth

if TYPE_CHECKING:
    from ....resources import PipelineResources

class FunASRSTTFactory(STTFactory):
    """Build streaming ASR for DashScope and compatible private endpoints."""

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, (ApiKeyAuth, NoAuth)):
            raise self._error(cfg, "auth_type_unsupported:api_key|none")
        if urlsplit(cfg.endpoint).scheme not in ("ws", "wss"):
            raise self._error(cfg, "websocket_endpoint_required")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg)
        if cfg.model.startswith(("fun-asr-flash-8k-realtime", "paraformer-realtime-8k-v2")):
            self._model_sample_rate(cfg, fixed=8000)
        if "max_sentence_silence" in cfg.params:
            pause = cfg.params["max_sentence_silence"]
            if type(pause) is not int or not 200 <= pause <= 6000:
                raise self._error(cfg, "invalid_param:max_sentence_silence")

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> FunASRSTT:
        return FunASRSTT(
            model=cfg.model,
            ws_url=cfg.endpoint,
            api_key=cfg.auth.api_key.get_secret_value() if isinstance(cfg.auth, ApiKeyAuth) else None,
            sample_rate=self._model_sample_rate(cfg),
            max_sentence_silence=self._int_param(cfg, "max_sentence_silence", PHONE_SENTENCE_SILENCE_MS),
            language=str(cfg.params.get("language", "zh")),
        )
