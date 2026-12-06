"""电话场景 LLM 节点的流式文本放行与零输出兜底。

设计约束（都是实测踩出来的）：

* **绝不丢弃模型产出**。旧实现在 EOF 会按"这句话像不像说完了"丢掉尾串，实测把
  ``（这句话没说完整，`` 这样的 9 个字整段丢弃，直接把可用回复变成一次重试，
  重试再失败就播兜底话术——一通电话里 27 次告警有相当一部分是这么来的。
* **不按文本形态判断回复好坏**。中文启发式（词表、语气词收尾、实义字符数）无法
  区分"支持私有化部署"这类语义完整的短句和真碎片：9 条真实回复全部被判成碎片。
  换任何非中文模型更是直接失效。整轮有没有产出才是可判定的客观事实。
* **重试不改请求体**。旧实现在重试时往 system 追加一句提示词，供应商前缀缓存整块
  失效（实测命中 94%→0%、重建 3608 tokens 按 125% 计费），首 token 反而更慢，
  而且那句"用一句简短完整的话重新回答"会把回复越压越短。零输出多为供应商侧偶发，
  原样重发即可，缓存 100% 命中。
* **回复长度交回提示词**。这里不注入任何关于长短、句式、标点的指令，客户在
  instructions 里怎么配就怎么生效。
"""

import random
import re
import time
from collections.abc import AsyncGenerator, Callable
from contextlib import aclosing

from livekit.agents import llm
from livekit.agents.types import FlushSentinel

from ..logging_utils import logger

# 句末标点。ASCII 句号只在后面跟空白／引号／结尾时才算句末，避免切开小数点与域名。
_SENTENCE_END = r"""(?:[。！？!?…]+|(?<!\.)\.(?!\.)(?=\s|["”’'」』）】]|$))["”’'」』）】]*"""
# 子句边界（中文逗号/顿号/分号/冒号）：细粒度放行让 TTS 连续合成，减少句间停顿（杠杆A）。
# 只用中文标点：ASCII 逗号可能是千分位（1,000），ASCII 分号/冒号多在代码/时间中，避免误切。
_CLAUSE_END = r"[，、；：]"
_RELEASE_BOUNDARY = re.compile(_SENTENCE_END + "|" + _CLAUSE_END)
# 迟迟不出现任何边界时，累积到这个字符数就先放一段，免得把整轮回复攥在手里。
# 纯长度阈值，不依赖任何语言的词表，换任何模型都是同一个行为。
_SEGMENT_FLUSH_CHARS = 4
# 兜底话术备多条随机取用：同一句道歉在一通电话里反复播出，用户会觉得 AI 卡住了，
# 而且它会以一字不差的文本沉进历史，变成"不管问什么都道歉"的 few-shot 范例。
_FALLBACKS = (
    "抱歉，我刚才没说清楚。您方便再说一遍吗？",
    "不好意思，刚才没听清您的意思，您能再说一次吗？",
    "抱歉，我没太听明白，您可以换个说法吗？",
    "不好意思，这边没跟上，麻烦您再说一遍好吗？",
)

ReplyChunk = llm.ChatChunk | str | FlushSentinel


def fallback_reply() -> str:
    """两次生成都零输出时，随机取一句兜底话术。"""
    return random.choice(_FALLBACKS)


class TruncatedOutput(llm.ChatChunk):
    """Terminal chunk from a provider that reports an output-token limit."""


class _ReplyText:
    """按句末标点分段放行，EOF 一律放行全部余量。

    放行的第一段直接决定 TTS 何时开始合成：``WebSocketSynthesisStream`` 要等第一段
    文本才发首个 ``TaskRequest``，而断句是 TTS 服务端做的（``TTSSentenceStart``），
    本层多攥一个字符就是实打实加在开口延迟上。所以这里只做"别卡住"，不做文本加工。
    """

    def __init__(self) -> None:
        self._pending = ""
        self._first = True

    def push(self, delta: str = "", *, final: bool = False) -> str:
        self._pending += delta
        cut = 0
        ready: list[str] = []
        for match in _RELEASE_BOUNDARY.finditer(self._pending):
            if not final and match.end() == len(self._pending) and match.group() == ".":
                break  # 下一个 delta 可能把它续成域名或小数（qidiangk.com／3.5）
            ready.append(self._pending[cut:match.end()])
            cut = match.end()
        rest = self._pending[cut:]
        threshold = 2 if self._first else _SEGMENT_FLUSH_CHARS
        # 不在数字/小数/千分位中途 flush（避免 12.99／3.5／1,000 被切断误读）；句末/子句边界仍正常放行。
        mid_number = bool(re.search(r"[0-9.]$|[0-9],$", rest))
        if final or (not ready and len(rest.strip()) >= threshold and not mid_number):
            ready.append(rest)
            cut = len(self._pending)
        self._pending = self._pending[cut:]
        output = "".join(ready)
        if output.strip():
            self._first = False
        return output

    def finish(self) -> str:
        """收尾：余量全部放行，一个字符都不丢。"""
        return self.push(final=True)


async def stream_phone_reply(
    generate: Callable[[llm.ChatContext], AsyncGenerator[ReplyChunk, None]], chat_ctx: llm.ChatContext,
) -> AsyncGenerator[ReplyChunk, None]:
    """放行模型的流式产出；整轮零输出才原样重发一次，两次都空则播兜底话术。"""
    for attempt in range(2):
        text = _ReplyText()
        has_output = False
        truncated = False
        request_id = None
        started_at = time.perf_counter()
        logged_first_text = False
        async with aclosing(generate(chat_ctx)) as chunks:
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
                # 有可播正文或有工具调用都算这一轮产出了东西；工具调用可以没有 accompanying
                # 文本。纯空白不算——那种轮次客户会听到一整轮静默，比一句道歉更糟。
                has_output = has_output or bool(content and content.strip()) or bool(delta and delta.tool_calls)
                if isinstance(chunk, llm.ChatChunk):
                    if chunk.usage is not None or spoken or (delta and (delta.tool_calls or delta.extra)):
                        if delta and delta.content != (spoken or None):
                            chunk = chunk.model_copy(update={"delta": delta.model_copy(update={"content": spoken or None})})
                        yield chunk
                elif spoken:
                    yield spoken
        tail = text.finish()
        if tail:
            yield tail
        if truncated:
            # 供应商报输出被上限截断：已产出的正文照常播报（走 has_output 分支返回，不会重发）。
            # 记这一条是为了区分"模型自己收尾"与"被 max_tokens 砍断"——后者是配置问题。
            logger.info("【LLM】供应商报输出截断，按已生成部分播报 requestId=%s", request_id)
        if has_output:
            return
        logger.warning("【LLM】整轮零输出 requestId=%s attempt=%d action=%s",
                       request_id, attempt, "retry" if attempt == 0 else "fallback")
    yield fallback_reply()
