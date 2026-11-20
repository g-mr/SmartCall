"""AliyunSTTFactory: provider-specific construction and prewarm."""

from __future__ import annotations

from typing import TYPE_CHECKING

from .... import config
from ... import PHONE_SENTENCE_SILENCE_MS
from .stt import AliyunSTT
from ....provider_factory import STTFactory
from ....session_contract import AliyunAkAuth, AliyunTokenAuth, AudioFormat, ModelConfig

if TYPE_CHECKING:
    from ....resources import PipelineResources


class AliyunSTTFactory(STTFactory):
    """``(stt, aliyun, nls)``：NLS 实时识别。认证 aliyun_ak／aliyun_token。"""

    _OPTIONS = ("max_sentence_silence", "enable_punctuation_prediction", "enable_inverse_text_normalization", "vocabulary_id")

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, (AliyunAkAuth, AliyunTokenAuth)):
            raise self._error(cfg, "auth_type_unsupported:aliyun_ak|aliyun_token")
        self._require_audio(cfg, audio)
        self._model_sample_rate(cfg, supported={8000, 16000})
        params = cfg.params
        if "max_sentence_silence" in params:
            pause = params["max_sentence_silence"]
            if type(pause) is not int or not 200 <= pause <= 2000:
                raise self._error(cfg, "invalid_param:max_sentence_silence")
        for key in ("enable_punctuation_prediction", "enable_inverse_text_normalization"):
            if key in params and type(params[key]) is not bool:
                raise self._error(cfg, f"invalid_param:{key}")
        if "vocabulary_id" in params and (not isinstance(params["vocabulary_id"], str) or not params["vocabulary_id"].strip()):
            raise self._error(cfg, "invalid_param:vocabulary_id")

    async def create(
        self, cfg: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> AliyunSTT:
        token_manager = resources.aliyun_token_manager(cfg.auth)  # 非 NLS 不会走到这里
        return AliyunSTT(
            appkey=cfg.auth.appkey.get_secret_value(),
            ws_url=cfg.endpoint,
            token_manager=token_manager,
            sample_rate=self._model_sample_rate(cfg),
            parameters={
                "max_sentence_silence": PHONE_SENTENCE_SILENCE_MS,
                **{key: cfg.params[key] for key in self._OPTIONS if key in cfg.params},
            },
            language=str(cfg.params.get("language", "zh")),
            prewarm_size=config.NLS_PREWARM_SIZE,
            prewarm_max_age=config.NLS_PREWARM_MAX_AGE,
        )

    async def prewarm(self, component: AliyunSTT) -> None:
        await component.wait_ready()
