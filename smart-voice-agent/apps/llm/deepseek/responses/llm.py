"""DeepSeek Responses uses stateless requests and provider-specific SSE events."""

from collections.abc import AsyncIterable
from typing import Any
from urllib.parse import urlsplit

import aiohttp
from livekit.agents import APIConnectionError, APIStatusError, APITimeoutError, llm
from livekit.agents.types import DEFAULT_API_CONNECT_OPTIONS, NOT_GIVEN, APIConnectOptions, NotGivenOr

from ....logging_utils import logger
from ...openai.responses.llm import responses_request_body
from ...phone_reply import TruncatedOutput
from ...sse import SSELLM, SSEStream


def responses_parameters(model: str, params: dict[str, Any]) -> dict[str, Any]:
    body = responses_request_body(model, params)
    # The Java snapshot restores visible messages and tool pairs, so it cannot replay
    # the reasoning history that thinking mode can require when tools are registered.
    reasoning = body.get("reasoning", {"effort": "none"})
    if not isinstance(reasoning, dict) or reasoning.get("effort") != "none":
        raise ValueError("deepseek_tool_history_requires_non_thinking")
    return {**body, "reasoning": reasoning}


class DeepSeekResponsesLLM(SSELLM):
    def __init__(self, *, model: str, endpoint: str, api_key: str, params: dict[str, Any]) -> None:
        super().__init__(model=model, endpoint=endpoint, api_key=api_key)
        self._params = params

    @property
    def provider(self) -> str:
        return "deepseek"

    async def check_api_key(self) -> None:
        endpoint = urlsplit(self._endpoint)
        if (endpoint.scheme, endpoint.hostname) != ("https", "api.deepseek.com") or endpoint.port not in (None, 443):
            return

        # Verify the key and warm the connection without generating a model response.
        timeout = aiohttp.ClientTimeout(total=5.0)
        try:
            async with self._client.get("https://api.deepseek.com/models", timeout=timeout,
                                        allow_redirects=False) as response:
                self._check_response_status(response)
                await response.read()
        except TimeoutError:
            raise APITimeoutError("DeepSeek authentication check timed out") from None
        except aiohttp.ClientError:
            raise APIConnectionError("DeepSeek authentication check could not connect") from None

    def chat(self, *, chat_ctx: llm.ChatContext, tools: list[llm.Tool] | None = None,
             conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
             parallel_tool_calls: NotGivenOr[bool] = NOT_GIVEN,
             tool_choice: NotGivenOr[llm.ToolChoice] = NOT_GIVEN,
             extra_kwargs: NotGivenOr[dict[str, Any]] = NOT_GIVEN) -> llm.LLMStream:
        overrides = {} if extra_kwargs is NOT_GIVEN else responses_parameters(self.model, extra_kwargs)
        items, _ = chat_ctx.to_provider_format("openai.responses")
        schemas = llm.ToolContext(tools or []).parse_function_tools("openai.responses")
        payload = {**self._params, **overrides, "model": self.model, "input": items,
                   "stream": True, "store": False}
        if schemas:
            payload["tools"] = schemas
        if tool_choice is not NOT_GIVEN:
            payload["tool_choice"] = (
                {"type": "function", "name": tool_choice["function"]["name"]}
                if isinstance(tool_choice, dict) else tool_choice
            )
        return _ResponsesStream(self, chat_ctx=chat_ctx, tools=tools or [], conn_options=conn_options,
                                payload=payload)


class _ResponsesStream(SSEStream):
    async def _consume(self, events: AsyncIterable[dict[str, Any]]) -> None:
        response_id = ""
        deltas: list[str] = []
        async for event in events:
            event_type = event.get("type")
            if event_type == "response.created":
                response_id = event["response"]["id"]
            elif event_type == "response.output_text.delta":
                delta = event["delta"]
                deltas.append(delta)
                self._emit_text(response_id, delta)
            elif event_type in ("response.completed", "response.incomplete"):
                response = event["response"]
                response_id = response["id"]
                if event_type == "response.incomplete" or response.get("status") == "incomplete":
                    reason = (response.get("incomplete_details") or {}).get("reason")
                    if reason == "max_output_tokens":
                        self._event_ch.send_nowait(TruncatedOutput(id=response_id))
                        self._emit_usage(response)
                        return
                    reason = "content_filter" if reason == "content_filter" else "unknown"
                    raise APIStatusError(f"DeepSeek response.incomplete ({reason})",
                                         request_id=response_id, retryable=False)
                self._reconcile_final_text(response, "".join(deltas))
                self._complete(response)
                return
            elif event_type in ("response.failed", "error"):
                raise APIStatusError(f"DeepSeek {event_type}", request_id=response_id, retryable=False)
        raise APIConnectionError("DeepSeek response stream ended before completion")

    def _emit_text(self, response_id: str, text: str) -> None:
        if text:
            self._event_ch.send_nowait(llm.ChatChunk(
                id=response_id, delta=llm.ChoiceDelta(role="assistant", content=text),
            ))

    def _reconcile_final_text(self, response: dict[str, Any], streamed: str) -> None:
        response_id = response["id"]
        final_text = "".join(
            part["text"] for item in response.get("output", []) if item["type"] == "message"
            for part in item.get("content", []) if part["type"] == "output_text"
        )
        if final_text and final_text != streamed:
            if final_text.startswith(streamed):
                self._emit_text(response_id, final_text[len(streamed):])
                logger.info("【LLM】DeepSeek 补齐流式尾部 responseId=%s 补齐=%d字",
                            response_id, len(final_text) - len(streamed))
            else:
                logger.warning("【LLM】DeepSeek 终帧与增量不一致 responseId=%s 增量=%d字 终帧=%d字",
                               response_id, len(streamed), len(final_text))

    def _complete(self, response: dict[str, Any]) -> None:
        response_id = response["id"]
        calls = [llm.FunctionToolCall(call_id=item["call_id"], name=item["name"], arguments=item["arguments"])
                 for item in response["output"] if item["type"] == "function_call"]
        if calls:
            self._event_ch.send_nowait(llm.ChatChunk(
                id=response_id, delta=llm.ChoiceDelta(role="assistant", tool_calls=calls),
            ))
        self._emit_usage(response)

    def _emit_usage(self, response: dict[str, Any]) -> None:
        if usage := response.get("usage"):
            self._event_ch.send_nowait(llm.ChatChunk(id=response["id"], usage=llm.CompletionUsage(
                prompt_tokens=usage["input_tokens"], completion_tokens=usage["output_tokens"],
                total_tokens=usage["total_tokens"],
                prompt_cached_tokens=(usage.get("input_tokens_details") or {}).get("cached_tokens") or 0,
                reasoning_tokens=(usage.get("output_tokens_details") or {}).get("reasoning_tokens") or 0,
            )))
