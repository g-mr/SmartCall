"""复用 LiveKit 的 Responses 流式文本与业务函数调用。"""

import re
from typing import Any
from urllib.parse import urlsplit

from livekit.agents import llm
from livekit.agents.types import NOT_GIVEN, NotGivenOr
from livekit.plugins.openai import responses

from ..request import request_body


_RUNTIME_FIELDS = frozenset({
    "model", "input", "tools", "tool_choice", "stream", "store", "previous_response_id",
    "conversation", "background",
})


def responses_request_body(model: str, params: dict[str, Any]) -> dict[str, Any]:
    body = request_body(params)
    for field in _RUNTIME_FIELDS:
        body.pop(field, None)

    max_completion_tokens = body.pop("max_completion_tokens", None)
    max_tokens = body.pop("max_tokens", None)
    if max_completion_tokens is not None or max_tokens is not None:
        body.setdefault("max_output_tokens", max_completion_tokens if max_completion_tokens is not None else max_tokens)

    effort = body.pop("reasoning_effort", None)
    if effort is not None:
        body.setdefault("reasoning", {"effort": effort})

    if re.match(r"^gpt-6(?:[.-]|$)", model.rsplit("/", 1)[-1].lower()):
        reasoning = body.get("reasoning")
        effort = reasoning.get("effort") if isinstance(reasoning, dict) else None
        if effort != "none":
            for field in ("temperature", "top_p", "top_logprobs"):
                body.pop(field, None)
            if isinstance(body.get("include"), list):
                body["include"] = [item for item in body["include"] if item != "message.output_text.logprobs"]
    body.pop("logprobs", None)
    return body


class OpenAIResponsesLLM(responses.LLM):
    @property
    def provider(self) -> str:
        return "openai"

    def __init__(self, *, model: str, endpoint: str, api_key: str, params: dict[str, Any]):
        # SDK 追加 /responses。允许填写兼容接口的基地址或完整请求地址。
        base_url = endpoint.rstrip("/").removesuffix("/responses").removesuffix("/chat/completions")
        # OpenAI 的响应 ID 会保留工具调用所需的推理上下文。兼容服务使用完整历史。
        native_openai = urlsplit(base_url).hostname == "api.openai.com"
        super().__init__(model=model, base_url=base_url, api_key=api_key,
                         use_websocket=False, store=native_openai)
        self._body = responses_request_body(model, params)

    def chat(self, *, extra_kwargs: NotGivenOr[dict[str, Any]] = NOT_GIVEN,
             **kwargs: Any) -> llm.LLMStream:
        extra = {} if extra_kwargs is NOT_GIVEN else dict(extra_kwargs)
        # SDK 将 extra_body 合并到请求顶层，保留厂商扩展参数的原始类型。
        if self._body:
            extra["extra_body"] = {**extra.get("extra_body", {}), **self._body}
        return super().chat(extra_kwargs=extra, **kwargs)
