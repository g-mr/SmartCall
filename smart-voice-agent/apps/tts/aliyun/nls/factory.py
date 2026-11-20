"""AliyunTTSFactory: provider-specific construction and prewarm."""

from __future__ import annotations

from typing import TYPE_CHECKING

from .... import config
from .tts import AliyunTTS
from ....provider_factory import TTSFactory
from ....session_contract import AliyunAkAuth, AliyunTokenAuth, AudioFormat, ModelConfig

if TYPE_CHECKING:
    from ....resources import PipelineResources


class AliyunTTSFactory(TTSFactory):
    """``(tts, aliyun, nls)``：NLS 流式合成。认证 aliyun_ak／aliyun_token。"""

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, (AliyunAkAuth, AliyunTokenAuth)):
            raise self._error(cfg, "auth_type_unsupported:aliyun_ak|aliyun_token")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg, supported={8000, 16000, 24000, 48000})
        self._require_voice(cfg)

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> AliyunTTS:
        token_manager = resources.aliyun_token_manager(cfg.auth)
        return AliyunTTS(
            appkey=cfg.auth.appkey.get_secret_value(),
            ws_url=cfg.endpoint,
            token_manager=token_manager,
            voice=self._require_voice(cfg),
            sample_rate=self._model_sample_rate(cfg),
            volume=cfg.params.get("volume"),
            speech_rate=cfg.params.get("speech_rate"),
            pitch_rate=cfg.params.get("pitch_rate"),
            prewarm_size=config.NLS_PREWARM_SIZE,
            prewarm_max_age=config.NLS_PREWARM_MAX_AGE,
        )

    async def prewarm(self, component: AliyunTTS) -> None:
        await component.wait_ready()
