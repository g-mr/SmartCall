"""供应商工厂契约：把 Java 会话快照里的 ``ModelConfig`` 建成 LiveKit SDK 组件。

设计（§6.5 L425-426）：
  * ``kind`` 固定为 ``stt``／``llm``／``tts``；``STTFactory``／``TTSFactory``／
    ``LLMFactory`` 分别把产物约束为 LiveKit 的 ``stt.STT``／``tts.TTS``／
    ``llm.LLM``。流、事件、异常与关闭协议直接复用 SDK，不再发明音频基类；
  * ``validate(config, audio)`` 只校验能力（认证类型／音频格式／必填参数），
    **不建连接、不读凭证**；``create(config, resources, audio)`` 才真正构造，并把
    需要清理的资源登记进 ``PipelineResources``（成功即登记、失败逆序释放）；
    ``audio`` 携带电话边界格式；模型接口采样率由适配器解析；
  * ``prewarm(component)`` 是统一预热契约：默认空实现，无 ``prewarm`` 的插件
    （如 FunASRSTT）走默认，池化插件由子类工厂覆写——agent 不按厂商分支调用。
    契约是 **可等待** 的：覆写实现必须等到可验证的就绪结果，预热或鉴权失败就抛
    异常，由 ``build_pipeline`` 在 ``session.prepared`` 之前上抛（§6.5 L432：后台
    ``start`` 返回不等于 prepared，不得假报就绪）。

注册键为 ``(kind, provider, adapter)``，见 ``providers/registry.py``。
"""

from __future__ import annotations

from abc import ABC, abstractmethod
from typing import TYPE_CHECKING, Any, Generic, TypeVar

from livekit.agents import llm, stt, tts

from .session_contract import AudioFormat, ModelConfig
from .audio_rates import model_sample_rate

if TYPE_CHECKING:  # 仅类型引用，避免与 resources 形成导入环
    from .resources import PipelineResources

T = TypeVar("T")


class ProviderConfigError(ValueError):
    """工厂能力校验失败：认证类型／音频格式／必填参数不满足本 provider。

    只携带 ``kind``／``provider``／原因码，不回显含凭证的原始输入值。
    """

    def __init__(self, kind: str, provider: str, reason: str, *, adapter: str | None = None) -> None:
        self.kind = kind
        self.provider = provider
        self.adapter = adapter
        self.reason = reason
        label = f"{kind}/{provider}" + (f"/{adapter}" if adapter else "")
        super().__init__(f"{label}: {reason}")


class ProviderFactory(ABC, Generic[T]):
    """把一份已校验的 ``ModelConfig`` 建成 SDK 组件；子类固定 ``kind`` 与产物类型。"""

    #: 注册维度之一，由 STTFactory／TTSFactory／LLMFactory 固定。
    kind: str = ""

    @abstractmethod
    def validate(self, config: ModelConfig, audio: AudioFormat | None) -> None:
        """校验 provider 能力（认证类型／音频格式／必填参数）。

        ``audio`` 是该槽位权威的音频格式（STT→input、TTS→output、LLM→None）：
        ``audio`` 是电话边界格式；模型接口采样率由适配器独立解析。
        不建连接、不读凭证；不满足时抛 :class:`ProviderConfigError`。
        """

    @abstractmethod
    async def create(
        self, config: ModelConfig, resources: "PipelineResources", audio: AudioFormat | None
    ) -> T:
        """构造 SDK 组件。

        所有需要清理的对象（SDK 组件、Token 管理器、连接池、后台任务）都必须
        登记进 ``resources``；构造中途失败时由 ``resources`` 逆序释放已登记项。
        """

    async def prewarm(self, component: T) -> None:
        """统一预热入口：默认空实现（§6.5 L430）。池化插件由子类工厂覆写。

        覆写实现**必须 await 到可验证的就绪结果**：预热／鉴权失败直接抛异常，
        不得吞掉后返回——否则会话会在模型不可用时照样上报 prepared，Java 随即
        拨 SIP 腿，失败被推迟到用户听到静音（§6.5 L432、§10.4 L602）。
        """

    # ---- 供子类复用的校验小工具 ----
    def _error(self, config: ModelConfig, reason: str) -> ProviderConfigError:
        return ProviderConfigError(self.kind, config.provider, reason, adapter=config.adapter)

    def _require_params(self, config: ModelConfig, *names: str) -> None:
        """声明式必填参数校验：缺失即失败，不回退 env／全局默认。"""
        missing = [n for n in names if n not in config.params]
        if missing:
            raise self._error(config, "missing_params:" + ",".join(sorted(missing)))

    def _param(self, config: ModelConfig, name: str, default: Any = None) -> Any:
        return config.params.get(name, default)

    def _int_param(self, config: ModelConfig, name: str, default: int | None = None) -> int:
        """读取整数扩展参数；缺失或非法时明确失败，不回退环境变量。"""
        raw = config.params.get(name, default)
        if raw is None:
            raise self._error(config, f"missing_params:{name}")
        try:
            return int(raw)
        except (TypeError, ValueError):
            raise self._error(config, f"invalid_param:{name}") from None

    def _require_voice(self, config: ModelConfig) -> str:
        if not config.voice:
            raise self._error(config, "missing_voice")
        return config.voice

    def _require_audio(self, config: ModelConfig, audio: AudioFormat | None) -> AudioFormat:
        """电话音频格式由会话配置提供，模型采样率另行解析。"""
        if audio is None:
            raise self._error(config, "missing_audio_format")
        return audio

    def _model_sample_rate(self, config: ModelConfig, *, fixed: int | None = None,
                           supported: set[int] | None = None) -> int:
        try:
            rate = model_sample_rate(config.params)
        except ValueError:
            raise self._error(config, "invalid_param:sample_rate") from None
        if fixed is not None and rate != fixed:
            raise self._error(config, f"sample_rate_requires:{fixed}")
        if supported is not None and rate not in supported:
            raise self._error(config, "unsupported_sample_rate")
        return rate


class STTFactory(ProviderFactory[stt.STT]):
    """产物约束为 ``stt.STT`` 的工厂基类。"""

    kind = "stt"


class TTSFactory(ProviderFactory[tts.TTS]):
    """产物约束为 ``tts.TTS`` 的工厂基类。"""

    kind = "tts"


class LLMFactory(ProviderFactory[llm.LLM]):
    """产物约束为 ``llm.LLM`` 的工厂基类。"""

    kind = "llm"
