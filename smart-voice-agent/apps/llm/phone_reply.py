"""Streaming text and incomplete-reply handling for the telephone LLM node."""

import re
import time
from collections.abc import AsyncGenerator, Callable
from contextlib import aclosing

from livekit.agents import llm
from livekit.agents.types import FlushSentinel

from ..logging_utils import logger

_SENTENCE_END = re.compile(r"""(?:[。！？!?]+|(?<!\.)\.(?!\.)(?=\s|["”’'」』）】]|$))["”’'」』）】]*""")
_HEAD_BOUNDARY = re.compile(r"[，；]")
_HEAD_FILLER = re.compile(r"^(?:(?:嗯|哦|啊|好|好的)[，、]\s*)+")
_HEAD_DEPENDENT_START = ("如果", "只要", "要是", "即使", "虽然", "因为", "既然", "假如", "等到", "等您", "等你", "至于", "关于")
_HEAD_DEPENDENT_END = ("您的", "你的", "我的", "我们的", "他们的", "如果", "因为", "比如", "需要的")
_HEAD_CLOSED_END = ("的", "了", "吗", "呢", "啊", "呀")
_PRONOUNS = ("您", "你", "我", "我们")
_CONNECTORS = ("还是", "或者", "比如", "例如", "如果", "因为", "所以", "然后")
_CLAUSE_OPENERS = (
    *_CONNECTORS, *_PRONOUNS, "我让", "我会让", "我可以让", "我帮您", "我来帮您", "我给您", "我们会让",
)
_SPEECH_HINT = "遵循已配置的话术和业务规则。允许自由回答时，先用短而完整的一句直接作答，再补充细节。"
_RETRY_HINT = "遵循已配置的话术和业务规则，用一句简短完整的话重新回答，并加上句末标点。"
_FALLBACK = "抱歉，我刚才没说清楚。您方便再说一遍吗？"
_PUNCTUATION = """。！？!?，,、；;：:…."“”‘’'「」『』（）【】"""
_OPEN_TAIL_MARKS = "，,、；;：:"

ReplyChunk = llm.ChatChunk | str | FlushSentinel


class TruncatedOutput(llm.ChatChunk):
    """Terminal chunk from a provider that reports an output-token limit."""


class _ReplyText:
    def __init__(self) -> None:
        self._pending = ""
        self._at_head = True

    def push(self, delta: str = "", *, final: bool = False) -> str:
        self._pending += delta
        start = 0
        ready = []
        for match in _SENTENCE_END.finditer(self._pending):
            if not final and match.end() == len(self._pending) and match.group() == ".":
                break  # The next delta may continue a domain name or a decimal.
            sentence = self._pending[start:match.end()]
            start = match.end()
            body = sentence.strip().strip(_PUNCTUATION).strip()
            if body and body not in _CLAUSE_OPENERS and not body.endswith(_CONNECTORS):
                ready.append(sentence)
        if self._at_head and not ready and not final:
            for match in _HEAD_BOUNDARY.finditer(self._pending, start):
                body = _HEAD_FILLER.sub("", self._pending[start:match.start()].strip().lstrip("“‘「『"))
                # Complete, substantive clauses only. A comma in a numeric or ASCII token
                # and a dependent clause must wait for the rest of the sentence.
                if (len(body) >= 8 and not body.startswith(_HEAD_DEPENDENT_START)
                        and body.endswith(_HEAD_CLOSED_END) and not body.endswith(_HEAD_DEPENDENT_END)):
                    ready.append(self._pending[start:match.end()])
                    start = match.end()
                    break
        if ready:
            self._at_head = False
        self._pending = self._pending[start:]
        return "".join(ready)

    def finish(self, *, truncated: bool) -> tuple[str, int]:
        # Re-evaluate terminal syntax without taking the early-clause path at EOF.
        self._at_head = False
        ready = self.push(final=not truncated)
        pending, self._pending = self._pending, ""
        tail = pending.strip()
        body = tail.strip(_PUNCTUATION).strip()
        # A provider can finish normally with a complete reply and no final mark.
        if (not truncated and any(char.isalnum() for char in body)
                and body not in _CLAUSE_OPENERS and not body.endswith(_CONNECTORS)
                and not tail.endswith(tuple(_OPEN_TAIL_MARKS))):
            return ready + pending, 0
        return ready, len(tail)


def _with_speech_hint(chat_ctx: llm.ChatContext, hint: str) -> llm.ChatContext:
    items = list(chat_ctx.items)
    if items and isinstance(items[0], llm.ChatMessage) and items[0].role in ("system", "developer"):
        items[0] = items[0].model_copy(update={"content": [*items[0].content, hint]})
    else:
        items.insert(0, llm.ChatMessage(role="system", content=[hint]))
    return llm.ChatContext(items)


async def stream_phone_reply(
    generate: Callable[[llm.ChatContext], AsyncGenerator[ReplyChunk, None]], chat_ctx: llm.ChatContext,
) -> AsyncGenerator[ReplyChunk, None]:
    """Stream complete sentences and retry once if neither speech nor a tool was emitted."""
    for attempt in range(2):
        text = _ReplyText()
        has_output = False
        truncated = False
        discarded_chars = 0
        request_id = None
        started_at = time.perf_counter()
        logged_first_text = False
        hint = _SPEECH_HINT if attempt == 0 else _RETRY_HINT
        async with aclosing(generate(_with_speech_hint(chat_ctx, hint))) as chunks:
            async for chunk in chunks:
                if isinstance(chunk, FlushSentinel):
                    yield chunk
                    continue
                delta = chunk.delta if isinstance(chunk, llm.ChatChunk) else None
                if isinstance(chunk, llm.ChatChunk):
                    request_id = chunk.id or request_id
                truncated = truncated or isinstance(chunk, TruncatedOutput)
                content = chunk if isinstance(chunk, str) else (delta.content if delta else None)
                if content and not logged_first_text:
                    logged_first_text = True
                    logger.info("【耗时】LLM 供应商首正文：%.0fms requestId=%s",
                                (time.perf_counter() - started_at) * 1000, request_id)
                spoken = text.push(content) if content else ""
                if delta and delta.tool_calls:
                    final_text, discarded = text.finish(truncated=truncated)
                    spoken += final_text
                    discarded_chars += discarded
                    has_output = True
                has_output = has_output or bool(spoken.strip())
                if isinstance(chunk, llm.ChatChunk):
                    if chunk.usage is not None or spoken or (delta and (delta.tool_calls or delta.extra)):
                        if delta and delta.content != (spoken or None):
                            chunk = chunk.model_copy(update={"delta": delta.model_copy(update={"content": spoken or None})})
                        yield chunk
                elif spoken:
                    yield spoken
        final_text, discarded = text.finish(truncated=truncated)
        discarded_chars += discarded
        if final_text:
            has_output = True
            yield final_text
        if truncated or discarded_chars:
            logger.info("【LLM】未完整收尾 requestId=%s truncated=%s discarded_chars=%d",
                        request_id, truncated, discarded_chars)
        if has_output:
            return
        logger.warning("【LLM】回复未生成可播报文本 requestId=%s truncated=%s action=%s",
                       request_id, truncated, "retry" if attempt == 0 else "fallback")
    yield _FALLBACK
