"""Public factory API and frozen built-in adapter registry."""

from ..provider_factory import (
    LLMFactory, ProviderConfigError, ProviderFactory, STTFactory, TTSFactory,
)
from .registry import (
    DEFAULT_REGISTRY, DuplicateRegistration, PrewarmFailure, ProviderRegistry,
    ProviderReturnType, RegistryError, UnknownAdapter, UnknownProvider,
)
from .builtin import register_builtins
from .pipeline import Pipeline, build_pipeline
from . import registry as _registry

register_builtins(DEFAULT_REGISTRY)


def create_registry(configure=None) -> ProviderRegistry:
    """内置工厂→部署注册回调→冻结；回调只在启动时登记，不连接模型。"""
    registry = ProviderRegistry()
    register_builtins(registry, freeze=False)
    if configure is not None:
        configure(registry)
    registry.freeze()
    return registry


def configure_providers(configure) -> None:
    """在 worker 接收任务前调用，扩展厂商无需编辑 Agent 或内置注册清单。"""
    global DEFAULT_REGISTRY
    registry = create_registry(configure)
    _registry.install_default_registry(registry)
    DEFAULT_REGISTRY = registry

__all__ = [
    "DEFAULT_REGISTRY", "Pipeline", "ProviderRegistry", "build_pipeline",
    "ProviderConfigError", "ProviderFactory", "STTFactory", "TTSFactory", "LLMFactory",
    "RegistryError", "DuplicateRegistration", "UnknownProvider", "UnknownAdapter",
    "ProviderReturnType", "PrewarmFailure",
    "create_registry", "configure_providers",
]
