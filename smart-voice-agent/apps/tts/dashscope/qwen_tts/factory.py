"""QwenTTSFactory: provider-specific construction and prewarm."""

from __future__ import annotations

from typing import TYPE_CHECKING

from .tts import QwenTTS
from .. import is_cosyvoice_model
from ..duplex import duplex_parameters
from ....provider_factory import TTSFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig, NoAuth

if TYPE_CHECKING:
    from ....resources import PipelineResources


class QwenTTSFactory(TTSFactory):
    """Build duplex TTS for DashScope and compatible private endpoints."""

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if is_cosyvoice_model(cfg.model):
            raise self._error(cfg, "cosyvoice_requires_cosyvoice_adapter")
        if not isinstance(cfg.auth, (ApiKeyAuth, NoAuth)):
            raise self._error(cfg, "auth_type_unsupported:api_key|none")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg)
        self._require_voice(cfg)

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> QwenTTS:
        return QwenTTS(
            model=cfg.model,
            ws_url=cfg.endpoint,
            api_key=cfg.auth.api_key.get_secret_value() if isinstance(cfg.auth, ApiKeyAuth) else None,
            voice=self._require_voice(cfg),
            sample_rate=self._model_sample_rate(cfg),
            extra_parameters=duplex_parameters(cfg.params),
        )

    async def prewarm(self, component: QwenTTS) -> None:
        await component.wait_ready()
