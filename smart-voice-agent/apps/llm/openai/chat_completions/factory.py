"""OpenAI 兼容 LLM 的工厂，复用两种协议的 API Key 认证和参数校验。"""

from typing import TYPE_CHECKING
from urllib.parse import urlsplit

from livekit.agents import llm

from ....provider_factory import LLMFactory
from ....session_contract import ApiKeyAuth, AudioFormat, ModelConfig
from ..request import request_body
from ..responses.llm import OpenAIResponsesLLM
from .llm import OpenAILLM, chat_request_body

if TYPE_CHECKING:
    from ....resources import PipelineResources


class OpenAILLMFactory(LLMFactory):
    def __init__(self, implementation: type[OpenAILLM] | type[OpenAIResponsesLLM] = OpenAILLM):
        self._implementation = implementation

    def validate(self, cfg: ModelConfig, audio: AudioFormat | None) -> None:
        if self._implementation is OpenAIResponsesLLM and urlsplit(cfg.endpoint).scheme not in ("http", "https"):
            raise self._error(cfg, "responses_requires_http_endpoint")
        if not isinstance(cfg.auth, ApiKeyAuth):
            raise self._error(cfg, "auth_type_unsupported:api_key")
        parse_body = request_body if self._implementation is OpenAIResponsesLLM else chat_request_body
        try:
            parse_body(cfg.params)
        except ValueError as exc:
            raise self._error(cfg, str(exc)) from None

    async def create(self, cfg: ModelConfig, resources: "PipelineResources",
                     audio: AudioFormat | None) -> llm.LLM:
        return self._implementation(model=cfg.model, endpoint=cfg.endpoint,
                                    api_key=cfg.auth.api_key.get_secret_value(), params=cfg.params)
