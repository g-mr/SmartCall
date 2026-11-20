"""LiveKit LLM adapter for the native DashScope HTTP generation endpoints."""

from collections.abc import AsyncIterable
from typing import Any

from livekit.agents import APIConnectionError, APIStatusError, llm
from livekit.agents.types import DEFAULT_API_CONNECT_OPTIONS, NOT_GIVEN, APIConnectOptions, NotGivenOr

from ...openai.request import request_body
from ...phone_reply import TruncatedOutput
from ...sse import SSELLM, SSEStream
from ..thinking import is_qwen4_max, prepare_qwen_phone_params


_RESERVED = frozenset({
    "model", "input", "messages", "parameters", "tools", "tool_choice", "stream", "stream_options",
    "incremental_output", "result_format",
})


def generation_parameters(params: dict[str, Any]) -> dict[str, Any]:
    body = request_body(params)
    if not _RESERVED.isdisjoint(body):
        raise ValueError("reserved_request_parameter")
    return body


def _messages(chat_ctx: llm.ChatContext, *, multimodal: bool) -> list[dict]:
    messages, _ = chat_ctx.to_provider_format("openai")
    for message in messages:
        message.pop("extra_content", None)
        content = message.get("content")
        if not multimodal or message["role"] == "tool" or content is None:
            continue
        if isinstance(content, str):
            message["content"] = [{"text": content}]
        else:
            message["content"] = [
                {"text": part["text"]} if part["type"] == "text" else {"image": part["image_url"]["url"]}
                for part in content
            ]
    return messages


class DashScopeLLM(SSELLM):
    def __init__(self, *, model: str, endpoint: str, api_key: str,
                 params: dict[str, Any], multimodal: bool) -> None:
        super().__init__(model=model, endpoint=endpoint, api_key=api_key, headers={"X-DashScope-SSE": "enable"})
        self._params = params
        self._multimodal = multimodal

    @property
    def provider(self) -> str:
        return "dashscope"

    def chat(self, *, chat_ctx: llm.ChatContext, tools: list[llm.Tool] | None = None,
             conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
             parallel_tool_calls: NotGivenOr[bool] = NOT_GIVEN,
             tool_choice: NotGivenOr[llm.ToolChoice] = NOT_GIVEN,
             extra_kwargs: NotGivenOr[dict[str, Any]] = NOT_GIVEN) -> llm.LLMStream:
        overrides = {} if extra_kwargs is NOT_GIVEN else generation_parameters(extra_kwargs)
        parameters = {**self._params, **overrides, "result_format": "message", "incremental_output": True}
        prepare_qwen_phone_params(self.model, self._endpoint, parameters)
        if parameters.get("enable_thinking") is False and not is_qwen4_max(self.model):
            parameters.pop("reasoning_effort", None)
        schemas = llm.ToolContext(tools or []).parse_function_tools("openai", strict=False)
        if schemas:
            parameters["tools"] = schemas
            if tool_choice is not NOT_GIVEN:
                parameters["tool_choice"] = tool_choice
            if parallel_tool_calls is not NOT_GIVEN:
                parameters["parallel_tool_calls"] = parallel_tool_calls
        payload = {"model": self.model, "input": {"messages": _messages(chat_ctx, multimodal=self._multimodal)},
                   "parameters": parameters}
        return _GenerationStream(self, chat_ctx=chat_ctx, tools=tools or [], conn_options=conn_options,
                                 payload=payload)


class _GenerationStream(SSEStream):
    async def _consume(self, events: AsyncIterable[dict[str, Any]]) -> None:
        calls: dict[int, llm.FunctionToolCall] = {}
        usage: dict[str, Any] = {}
        request_id = ""
        finish_reason = None
        truncation_reported = False
        async for event in events:
            request_id = event.get("request_id") or request_id
            if event.get("code"):
                raise APIStatusError("DashScope returned a generation error", request_id=request_id, retryable=False)
            usage.update(event.get("usage") or {})
            choices = (event.get("output") or {}).get("choices") or []
            if not choices:
                continue
            choice = choices[0]
            if choice.get("finish_reason") not in (None, "", "null"):
                finish_reason = choice["finish_reason"]
            message = choice.get("message") or {}
            content = message.get("content")
            if isinstance(content, list):
                content = "".join(part.get("text") or "" for part in content)
            if content or (finish_reason == "length" and not truncation_reported):
                chunk_type = TruncatedOutput if finish_reason == "length" else llm.ChatChunk
                truncation_reported = finish_reason == "length"
                self._event_ch.send_nowait(chunk_type(
                    id=request_id, delta=llm.ChoiceDelta(role="assistant", content=content or None),
                ))
            for index, part in enumerate(message.get("tool_calls") or []):
                tool_index = part.get("index")
                call = calls.setdefault(index if tool_index is None else tool_index,
                                        llm.FunctionToolCall(call_id="", name="", arguments=""))
                function = part.get("function") or {}
                call.call_id += part.get("id") or ""
                call.name += function.get("name") or ""
                call.arguments += function.get("arguments") or ""

        if finish_reason is None:
            raise APIConnectionError("DashScope generation stream ended before completion")
        if calls and finish_reason in ("stop", "tool_calls"):
            tool_calls = [calls[index] for index in sorted(calls)]
            if any(not call.call_id or not call.name for call in tool_calls):
                raise APIStatusError("Incomplete DashScope tool call", request_id=request_id, retryable=False)
            self._event_ch.send_nowait(llm.ChatChunk(
                id=request_id, delta=llm.ChoiceDelta(role="assistant", tool_calls=tool_calls),
            ))
        if usage:
            prompt_tokens = usage.get("input_tokens") or 0
            completion_tokens = usage.get("output_tokens") or 0
            self._event_ch.send_nowait(llm.ChatChunk(id=request_id, usage=llm.CompletionUsage(
                prompt_tokens=prompt_tokens, completion_tokens=completion_tokens,
                total_tokens=usage.get("total_tokens") or prompt_tokens + completion_tokens,
                prompt_cached_tokens=(usage.get("input_tokens_details") or {}).get("cached_tokens") or 0,
                reasoning_tokens=(usage.get("output_tokens_details") or {}).get("reasoning_tokens") or 0,
            )))
