"""LiveKit LLM adapter for the native DashScope HTTP generation endpoints."""

import re
from collections.abc import AsyncIterable
from typing import Any

from livekit.agents import APIConnectionError, APIStatusError, llm
from livekit.agents.types import DEFAULT_API_CONNECT_OPTIONS, NOT_GIVEN, APIConnectOptions, NotGivenOr

from ....logging_utils import logger
from ...openai.request import request_body
from ...phone_reply import TruncatedOutput
from ...sse import SSELLM, SSEStream
from ..thinking import is_qwen4_max, prepare_qwen_phone_params


_RESERVED = frozenset({
    "model", "input", "messages", "parameters", "tools", "tool_choice", "stream", "stream_options",
    "incremental_output", "result_format",
})
# 百炼只给名单内的千问文本模型接受 cache_control 标记，其余型号发过去会报参数错误。
# 名单外的模型不标记即可，仍走厂商默认的隐式缓存。
_CACHEABLE_QWEN = re.compile(
    r"qwen(?:(?:4|3\.[5-8])-(?:max|plus|flash)(?:-0902)?|-(?:max|plus|flash)"
    r"|3-coder-flash|3\.8-(?:2\.4t-a95b|27b))(?:-\d{4}-\d{2}-\d{2})?",
    re.IGNORECASE,
)


def generation_parameters(params: dict[str, Any]) -> dict[str, Any]:
    body = request_body(params)
    if not _RESERVED.isdisjoint(body):
        raise ValueError("reserved_request_parameter")
    return body


def _mark_preamble_cache(messages: list[dict]) -> None:
    """在开头 system 区块的最后一条上打显式缓存标记。

    缓存块从 messages 开头算到标记处，正好盖住每轮字节一致的人设；之后不断增长的
    对话历史落在缓存块外，不影响它命中，prefill 因此能复用，首 token 随之提前。
    """
    index = 0
    while index < len(messages) and messages[index]["role"] in ("system", "developer"):
        index += 1
    if index == 0:
        return
    message = messages[index - 1]
    content = message.get("content")
    if isinstance(content, str):
        message["content"] = content = [{"type": "text", "text": content}]
    if not content:
        return
    content[-1]["cache_control"] = {"type": "ephemeral"}


def _messages(chat_ctx: llm.ChatContext, *, multimodal: bool, cache_preamble: bool) -> list[dict]:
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
    if cache_preamble:
        _mark_preamble_cache(messages)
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
        payload = {"model": self.model,
                   "input": {"messages": _messages(chat_ctx, multimodal=self._multimodal,
                                                    cache_preamble=_CACHEABLE_QWEN.fullmatch(self.model) is not None)},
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
            # finish_reason 是区分“模型自己收尾”与“被输出上限截断”的唯一依据：回复异常
            # 简短时，stop 说明是模型主动 EOS（上下文污染或提示词问题），length 才是 token
            # 上限。不记它就只能靠 truncated 反推，定位不了根因。
            if finish_reason != "stop":
                logger.warning("【LLM】DashScope 非 stop 收尾 finish_reason=%s output_tokens=%d requestId=%s",
                               finish_reason, completion_tokens, request_id)
            else:
                logger.debug("【LLM】DashScope 收尾 finish_reason=stop output_tokens=%d requestId=%s",
                             completion_tokens, request_id)
            # 百炼的缓存明细挂在 prompt_tokens_details 下，与 OpenAI 兼容口径同名；
            # 旧字段名留着做回退，两种写法都能读到命中与新建的 token 数。
            details = usage.get("prompt_tokens_details") or usage.get("input_tokens_details") or {}
            self._event_ch.send_nowait(llm.ChatChunk(id=request_id, usage=llm.CompletionUsage(
                prompt_tokens=prompt_tokens, completion_tokens=completion_tokens,
                total_tokens=usage.get("total_tokens") or prompt_tokens + completion_tokens,
                prompt_cached_tokens=details.get("cached_tokens") or 0,
                cache_creation_tokens=details.get("cache_creation_input_tokens") or 0,
                reasoning_tokens=(usage.get("output_tokens_details") or {}).get("reasoning_tokens") or 0,
            )))
