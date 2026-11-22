"""复用 LiveKit 的 Responses 流式文本与业务函数调用。"""

import re
from typing import Any
from urllib.parse import urlsplit

from livekit.agents import llm
from livekit.agents.types import NOT_GIVEN, NotGivenOr
from livekit.plugins.openai import responses
# responses 包只导出 LLM，流类型要从子模块取（注解在定义期求值，取不到会 import 失败）。
from livekit.plugins.openai.responses.llm import LLMStream as ResponsesLLMStream
from openai.types.responses import ResponseIncompleteEvent

from ....logging_utils import logger
from ...phone_reply import TruncatedOutput
from ..request import request_body


_RUNTIME_FIELDS = frozenset({
    "model", "input", "tools", "tool_choice", "stream", "store", "previous_response_id",
    "conversation", "background",
})
# 这两种收尾原因都代表"文本没问题，只是被截断"，与 openai/chat_completions 的
# length／content_filter 口径一致：播已生成的部分，好过整轮静默再退化成兜底话术。
_TRUNCATION_REASONS = frozenset({"max_output_tokens", "content_filter"})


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


def _degrade_truncation(stream: ResponsesLLMStream) -> None:
    """把 ``response.incomplete`` 的截断收尾降级为可播报的 ``TruncatedOutput``。

    SDK 对 ``response.incomplete`` 一律抛 ``APIStatusError``，异常在流末尾才冒出，此前
    已产出的正文全部作废，电话侧表现为整轮静默。改成与其余三个 provider 相同的口径：
    截断就播已生成的部分，只留一条日志区分"模型自己收尾"与"被上限砍断"。
    """
    original = stream._handle_response_incomplete

    def handle(event: ResponseIncompleteEvent) -> None:
        details = event.response.incomplete_details
        reason = details.reason if details else None
        if reason not in _TRUNCATION_REASONS:
            original(event)  # 其余原因仍按 SDK 口径抛错
            return
        # websocket 传输以本标记判定本轮正常收尾，不置位会紧跟一个假的连接错误。
        stream._response_completed = True
        response_id = event.response.id
        stream._event_ch.send_nowait(TruncatedOutput(id=response_id))
        if usage := event.response.usage:
            cached = usage.input_tokens_details
            stream._event_ch.send_nowait(llm.ChatChunk(id=response_id, usage=llm.CompletionUsage(
                prompt_tokens=usage.input_tokens, completion_tokens=usage.output_tokens,
                total_tokens=usage.total_tokens,
                prompt_cached_tokens=cached.cached_tokens if cached else 0,
                cache_creation_tokens=cached.cache_write_tokens if cached else 0,
            )))
        logger.info("【LLM】Responses 输出截断，按已生成部分播报 reason=%s responseId=%s",
                    reason, response_id)

    # chat() 是同步方法，构造与打补丁之间没有 await 点，后台流任务读不到未打补丁的版本。
    stream._handle_response_incomplete = handle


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
        stream = super().chat(extra_kwargs=extra, **kwargs)
        # The pinned SDK turns every incomplete response into a hard error.
        _degrade_truncation(stream)
        return stream
