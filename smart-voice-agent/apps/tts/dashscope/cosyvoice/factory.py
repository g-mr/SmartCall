"""Build the CosyVoice adapter from the call's model snapshot."""

from __future__ import annotations

from typing import TYPE_CHECKING

from .tts import CosyVoiceTTS
from .. import is_cosyvoice_model
from ..duplex import duplex_parameters
from ....provider_factory import TTSFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig

if TYPE_CHECKING:
    from ....resources import PipelineResources


class CosyVoiceTTSFactory(TTSFactory):
    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not is_cosyvoice_model(cfg.model):
            raise self._error(cfg, "unsupported_model")
        if not isinstance(cfg.auth, ApiKeyAuth):
            raise self._error(cfg, "auth_type_unsupported:api_key")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg)
        self._require_voice(cfg)

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> CosyVoiceTTS:
        parameters = duplex_parameters(cfg.params)
        instruction = parameters.get("instruction")
        if not isinstance(instruction, str) or not instruction.strip():
            parameters.pop("instruction", None)
        return CosyVoiceTTS(
            model=cfg.model,
            ws_url=cfg.endpoint,
            api_key=cfg.auth.api_key.get_secret_value(),
            voice=self._require_voice(cfg),
            sample_rate=self._model_sample_rate(cfg),
            extra_parameters=parameters,
        )

    async def prewarm(self, component: CosyVoiceTTS) -> None:
        await component.wait_ready()
