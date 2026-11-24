"""Route native DashScope text and multimodal generation by the configured URL."""

import re
from typing import TYPE_CHECKING
from urllib.parse import urlsplit

from ....provider_factory import LLMFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig
from ..thinking import is_qwen4_max
from .llm import DashScopeLLM, generation_parameters

if TYPE_CHECKING:
    from ....resources import PipelineResources


_TEXT_PATH = "/api/v1/services/aigc/text-generation/generation"
_MULTIMODAL_PATH = "/api/v1/services/aigc/multimodal-generation/generation"
_QWEN38_SEARCH_MODELS = re.compile(r"qwen3\.8-(?:max(?:-0902)?|flash)(?:-\d{4}-\d{2}-\d{2})?", re.IGNORECASE)


class DashScopeLLMFactory(LLMFactory):
    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, ApiKeyAuth):
            raise self._error(cfg, "auth_type_unsupported:api_key")
        endpoint = urlsplit(cfg.endpoint.rstrip("/"))
        if endpoint.scheme not in ("http", "https") or endpoint.path not in (_TEXT_PATH, _MULTIMODAL_PATH):
            raise self._error(cfg, "dashscope_requires_native_generation_endpoint")
        if endpoint.path == _TEXT_PATH and is_qwen4_max(cfg.model):
            raise self._error(cfg, "qwen4_max_requires_multimodal_endpoint")
        try:
            parameters = generation_parameters(cfg.params)
        except ValueError as exc:
            raise self._error(cfg, str(exc)) from None
        if (parameters.get("enable_search") is True and endpoint.path == _TEXT_PATH
                and _QWEN38_SEARCH_MODELS.fullmatch(cfg.model)):
            raise self._error(cfg, "dashscope_web_search_requires_multimodal_endpoint")

    async def create(self, cfg: ModelConfig, resources: "PipelineResources",
                     audio: AudioFormat | None) -> DashScopeLLM:
        endpoint = cfg.endpoint.rstrip("/")
        return DashScopeLLM(
            model=cfg.model, endpoint=endpoint, api_key=cfg.auth.api_key.get_secret_value(),
            params=generation_parameters(cfg.params), multimodal=urlsplit(endpoint).path == _MULTIMODAL_PATH,
        )

    async def prewarm(self, component: DashScopeLLM) -> None:
        await component.prewarm_connection()
