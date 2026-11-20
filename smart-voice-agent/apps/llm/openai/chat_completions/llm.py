"""复用 LiveKit 的流式 OpenAI 客户端，模型参数统一作为请求体扩展。"""

from typing import Any

from livekit.agents import llm
from livekit.plugins import openai
from openai import AsyncClient
from openai.types.chat.chat_completion_chunk import Choice

from ...dashscope.thinking import prepare_qwen_phone_params
from ...phone_reply import TruncatedOutput
from ..request import request_body


_RUNTIME_FIELDS = frozenset({"model", "messages", "tools", "tool_choice", "stream", "stream_options"})


def chat_request_body(params: dict[str, Any]) -> dict[str, Any]:
    body = request_body(params)
    # SDK 将 extra_body 合并到顶层。只检查会覆盖实际请求的同名字段。
    if not _RUNTIME_FIELDS.isdisjoint(body):
        raise ValueError("reserved_request_parameter")
    return body


class OpenAILLM(openai.LLM):
    @property
    def provider(self) -> str:
        return "openai"

    def __init__(self, *, model: str, endpoint: str, api_key: str, params: dict[str, Any],
                 client: AsyncClient | None = None):
        # OpenAI SDK 会将 extra_body 合并到请求 JSON 顶层；temperature、top_p 和
        # enable_thinking 等均保持厂商原始类型，不在公共调度层维护参数白名单。
        base_url = endpoint.rstrip("/").removesuffix("/chat/completions")
        body = chat_request_body(params)
        prepare_qwen_phone_params(model, base_url, body)
        super().__init__(model=model, base_url=base_url, api_key=api_key,
                         extra_body=body, client=client)

    def chat(self, **kwargs: Any) -> llm.LLMStream:
        stream = super().chat(**kwargs)
        parse_choice = stream._parse_choice

        def parse_with_finish_reason(request_id: str, choice: Choice, thinking_filter) -> llm.ChatChunk | None:
            chunk = parse_choice(request_id, choice, thinking_filter)
            if choice.finish_reason in ("length", "content_filter"):
                return TruncatedOutput(id=request_id, delta=chunk.delta if chunk is not None else None)
            return chunk

        # The pinned SDK parses the finish reason but omits it from its ChatChunk.
        stream._parse_choice = parse_with_finish_reason
        return stream
