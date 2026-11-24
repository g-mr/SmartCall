"""DoubaoTTSFactory: provider-specific construction and prewarm."""

from __future__ import annotations

from typing import TYPE_CHECKING

from .... import config
from .tts import DoubaoTTS
from ....provider_factory import TTSFactory
from ....session_contract import ApiKeyAuth, AudioFormat, DoubaoAuth, ModelConfig

if TYPE_CHECKING:
    from ....resources import PipelineResources


class DoubaoTTSFactory(TTSFactory):
    """``(tts, doubao, seed_tts)``：豆包 2.0 双向流式合成。"""

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, (ApiKeyAuth, DoubaoAuth)):
            raise self._error(cfg, "auth_type_unsupported:api_key|doubao_app")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg)
        self._require_voice(cfg)

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> DoubaoTTS:
        voice = self._require_voice(cfg)
        resource_id = cfg.model
        # 控制台分配的 S_ 槽位用于复刻和设计，两者均由 ICL 资源合成。
        if resource_id == "seed-tts-2.0" and voice.startswith("S_"):
            resource_id = "seed-icl-2.0"
        return DoubaoTTS(
            auth=cfg.auth,
            ws_url=cfg.endpoint,
            resource_id=resource_id,
            speaker=voice,
            sample_rate=self._model_sample_rate(cfg),
            speech_rate=cfg.params.get("speech_rate"),
            loudness_rate=cfg.params.get("loudness_rate", cfg.params.get("volume")),
            prewarm_size=config.DOUBAO_PREWARM_SIZE,
            prewarm_max_age=config.DOUBAO_PREWARM_MAX_AGE,
        )

    async def prewarm(self, component: DoubaoTTS) -> None:
        await component.wait_ready()
