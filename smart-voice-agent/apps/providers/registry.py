"""Trusted, frozen (kind, provider, adapter) factory registry.

Registration never opens connections or reads credentials. Factories are
stateless; mutable connections and recognizer state belong to individual calls.
"""

from __future__ import annotations

from livekit.agents import llm, stt, tts

from ..logging_utils import redact_secrets
from ..provider_factory import ProviderFactory
from ..session_contract import ModelConfig
from .compat import legacy_adapter

_EXPECTED_TYPE = {"stt": stt.STT, "llm": llm.LLM, "tts": tts.TTS}
RegistryKey = tuple[str, str, str]


class RegistryError(RuntimeError):
    """Factory registration or resolution failed."""


class DuplicateRegistration(RegistryError):
    """Duplicate triple; never silently replace a factory."""


class UnknownProvider(RegistryError):
    """The provider is not registered for this capability."""


class UnknownAdapter(RegistryError):
    """The requested adapter is missing or unregistered."""


class ProviderReturnType(RegistryError):
    """Factory returned a component with the wrong SDK base type."""


class PrewarmFailure(RegistryError):
    def __init__(self, kind: str, provider: str, cause: BaseException,
                 *, adapter: str | None = None) -> None:
        super().__init__(
            f"({kind}, {provider}, {adapter}) 预热失败："
            f"{type(cause).__name__}: {redact_secrets(cause)}"
        )
        self.kind, self.provider, self.adapter = kind, provider, adapter


class ProviderRegistry:
    def __init__(self) -> None:
        self._factories: dict[RegistryKey, ProviderFactory] = {}
        self._frozen = False

    def register(self, kind: str, provider: str, adapter: str,
                 factory: ProviderFactory) -> None:
        key = (kind, provider, adapter)
        if self._frozen:
            raise RegistryError(f"注册表已冻结，拒绝注册 {key}")
        if kind not in _EXPECTED_TYPE:
            raise RegistryError(f"未知 kind：{kind}")
        if not provider or not adapter:
            raise RegistryError("provider 和 adapter 必须显式指定")
        if not isinstance(factory, ProviderFactory) or factory.kind != kind:
            raise RegistryError(f"{key} 的工厂必须是 kind 匹配的 ProviderFactory 子类")
        if key in self._factories:
            raise DuplicateRegistration(f"重复注册 {key}")
        self._factories[key] = factory

    def freeze(self) -> None:
        self._frozen = True

    def get(self, kind: str, provider: str, adapter: str) -> ProviderFactory:
        if not any(k[:2] == (kind, provider) for k in self._factories):
            raise UnknownProvider(f"未注册的供应商 ({kind}, {provider})")
        try:
            return self._factories[(kind, provider, adapter)]
        except KeyError:
            raise UnknownAdapter(f"未注册的适配器 ({kind}, {provider}, {adapter})") from None

    def key_for(self, kind: str, config: ModelConfig) -> RegistryKey:
        if not any(k[:2] == (kind, config.provider) for k in self._factories):
            raise UnknownProvider(f"未注册的供应商 ({kind}, {config.provider})")
        adapter = config.adapter if config.adapter is not None else legacy_adapter(kind, config)
        if adapter is None:
            raise UnknownAdapter(f"({kind}, {config.provider}) 必须显式指定 adapter")
        return kind, config.provider, adapter

    def resolve(self, kind: str, config: ModelConfig) -> ProviderFactory:
        return self.get(*self.key_for(kind, config))

    def keys(self) -> list[RegistryKey]:
        return sorted(self._factories)


DEFAULT_REGISTRY = ProviderRegistry()
_runtime_started = False


def default_registry() -> ProviderRegistry:
    """第一次构建通话后禁止更换进程级注册表。"""
    global _runtime_started
    _runtime_started = True
    return DEFAULT_REGISTRY


def install_default_registry(registry: ProviderRegistry) -> None:
    """仅供受信 worker 启动代码使用，不接受会话数据驱动的注册。"""
    global DEFAULT_REGISTRY
    if _runtime_started:
        raise RegistryError("worker 已开始处理通话，不能更换模型注册表")
    registry.freeze()
    DEFAULT_REGISTRY = registry
