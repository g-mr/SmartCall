"""Build the DeepSeek Responses adapter from the LLM slot configuration."""

from typing import TYPE_CHECKING
from urllib.parse import urlsplit

from ....provider_factory import LLMFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig
from .llm import DeepSeekResponsesLLM, responses_parameters

if TYPE_CHECKING:
    from ....resources import PipelineResources


class DeepSeekLLMFactory(LLMFactory):
    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if not isinstance(cfg.auth, ApiKeyAuth):
            raise self._error(cfg, "auth_type_unsupported:api_key")
        endpoint = urlsplit(cfg.endpoint.rstrip("/"))
        if endpoint.scheme not in ("http", "https") or endpoint.path.endswith("/chat/completions"):
            raise self._error(cfg, "deepseek_requires_responses_endpoint")
        try:
            responses_parameters(cfg.model, cfg.params)
        except ValueError as exc:
            raise self._error(cfg, str(exc)) from None

    async def create(self, cfg: ModelConfig, resources: "PipelineResources",
                     audio: AudioFormat | None) -> DeepSeekResponsesLLM:
        endpoint = cfg.endpoint.rstrip("/")
        if not endpoint.endswith("/responses"):
            endpoint += "/responses"
        return DeepSeekResponsesLLM(
            model=cfg.model, endpoint=endpoint, api_key=cfg.auth.api_key.get_secret_value(),
            params=responses_parameters(cfg.model, cfg.params),
        )

    async def prewarm(self, component: DeepSeekResponsesLLM) -> None:
        await component.check_api_key()
