"""发给 LLM 前的历史护栏：被打断的 AI 发言还原成完整生成文本，超预算的旧对话整段丢弃。

system instructions 与工具定义每轮字节一致，是供应商前缀缓存的命中依据，不能改动；
真正会无限增长的是历史对话——实测一通电话 prompt 从 3520 涨到 7004 tokens，prefill
时长随之线性上升。本模块只裁历史，且保证不拆散工具调用与其结果的配对。

**打断还原**：AI 被打断时，SDK 按 TTS 的播放进度截断 ``chat_ctx`` 里的 assistant
文本并置 ``interrupted=True``，而 ``interrupted`` 标记在供应商序列化时会被丢掉。模型
于是只看到"自己说了半句就停"，下一轮照着这个范例继续输出更短的碎片——实测同一轮
同样 27 个 completion tokens，未被打断得到完整 44 字价格话术，被打断后历史里只剩
15 字。这里按调用方给的 resolver 把完整生成文本还原回去，让 assistant 通道里每一条
都是模型真正想说的话。

还原**只作用于发给模型的这一份**：SDK 内部保存的 chat_ctx、上报 Java 的对话记录走
各自的口径，不受本函数影响。裁剪同样只作用于这一份，因此不会让会话状态缺轮。
"""

from collections.abc import Callable
from dataclasses import dataclass
from typing import Any

from livekit.agents import llm

from ..logging_utils import logger

# 历史消息的字符预算（中文按 1 字符≈1 token 保守估算）。正常通话远低于此值，
# 只在长通话与转人工恢复灌入大量历史时才触发，属于防膨胀护栏而常态不裁剪。
_HISTORY_CHAR_BUDGET = 4000
# 预算再紧也保留最近若干条：刚说过的话被裁掉会让 AI 当场失忆
_KEEP_RECENT_ITEMS = 6
# 单条超长消息保留首尾，中间省略
_MAX_ITEM_CHARS = 400
_OMIT_MARK = "…（中间内容已省略）…"

# 入参是一条历史项，返回它应当替换成的完整文本；无需替换时返回 None。
FullTextResolver = Callable[[Any], str | None]


@dataclass(frozen=True)
class ContextStats:
    """一次整理的结果，供上层打点；未发生任何改动时各计数为 0。"""

    items_before: int
    items_after: int
    chars_before: int
    chars_after: int
    dropped: int
    truncated: int
    restored: int

    @property
    def acted(self) -> bool:
        return self.dropped > 0 or self.truncated > 0 or self.restored > 0


def _text_of(item: Any) -> str:
    """取一条历史项的文本内容；非消息项（工具调用等）返回空串。"""
    if not isinstance(item, llm.ChatMessage):
        return ""
    parts: list[str] = []
    for block in item.content:
        if isinstance(block, str):
            parts.append(block)
        else:
            parts.append(str(getattr(block, "text", "") or ""))
    return "".join(parts)


def _item_chars(item: Any) -> int:
    return len(_text_of(item)) or 64  # 工具项没有正文，按固定小额计入，避免被当成零成本


def _is_tool_item(item: Any) -> bool:
    return isinstance(item, (llm.FunctionCall, llm.FunctionCallOutput))


def _clip(text: str, max_chars: int) -> str:
    """超长消息保留首尾，中间省略——头尾通常各含一半的关键信息。"""
    if len(text) <= max_chars:
        return text
    head = max_chars // 2
    tail = max_chars - head
    return text[:head] + _OMIT_MARK + text[-tail:]


def _retext(item: Any, text: str) -> Any:
    return item.model_copy(update={"content": [text]})


def _clip_message(item: Any, max_chars: int) -> tuple[Any, bool]:
    if not isinstance(item, llm.ChatMessage) or not all(isinstance(block, str) for block in item.content):
        return item, False
    text = _text_of(item)
    clipped = _clip(text, max_chars)
    if clipped == text:
        return item, False
    return _retext(item, clipped), True


def _restore(item: Any, full_text: FullTextResolver | None) -> tuple[Any, bool]:
    """把被打断而截断的 assistant 发言换回完整生成文本。"""
    if full_text is None or not isinstance(item, llm.ChatMessage) or item.role != "assistant":
        return item, False
    if not all(isinstance(block, str) for block in item.content):
        return item, False  # 多模态块不重建，避免丢掉非文本部分
    full = full_text(item)
    if not full or full == _text_of(item):
        return item, False
    return _retext(item, full), True


def compose(
    chat_ctx: llm.ChatContext,
    *,
    full_text: FullTextResolver | None = None,
    char_budget: int = _HISTORY_CHAR_BUDGET,
    keep_recent: int = _KEEP_RECENT_ITEMS,
    max_item_chars: int = _MAX_ITEM_CHARS,
) -> tuple[llm.ChatContext, ContextStats]:
    """整理出发给模型的上下文，并返回整理统计。

    保留 system／developer、本轮用户消息，以及最近的对话项。
    其余按"从新到旧"累加，超出预算的旧对话丢弃；丢弃边界若落在工具项上则继续后移，
    保证保留区不会以孤立的工具调用或工具结果开头（那样模型接口会直接报错）。
    保留下来的 assistant 消息再过一道还原，把被打断截断的发言换回完整生成文本。
    """
    items = list(chat_ctx.items)
    chars_before = sum(_item_chars(i) for i in items)

    head: list[Any] = []
    history = items
    if items and isinstance(items[0], llm.ChatMessage) and items[0].role in ("system", "developer"):
        head, history = [items[0]], items[1:]

    current_user = next((index for index in range(len(history) - 1, -1, -1)
                         if isinstance(history[index], llm.ChatMessage) and history[index].role == "user"),
                        len(history))
    keep_from = min(max(0, len(history) - keep_recent), current_user)
    used = sum(_item_chars(i) for i in history[keep_from:])
    cursor = keep_from
    while cursor > 0 and used + _item_chars(history[cursor - 1]) <= char_budget:
        cursor -= 1
        used += _item_chars(history[cursor])
    # Keep a complete tool sequence when the budget lands inside it.
    while 0 < cursor < len(history) and _is_tool_item(history[cursor]):
        cursor -= 1
    kept: list[Any] = []
    dropped = 0
    truncated = 0
    restored = 0
    for index, item in enumerate(history):
        if isinstance(item, llm.ChatMessage) and item.role in ("system", "developer"):
            kept.append(item)
            continue
        if index < keep_from:
            if index < cursor:
                dropped += 1
                continue
            item, clipped = _clip_message(item, max_item_chars)
            truncated += int(clipped)
        item, was_restored = _restore(item, full_text)
        restored += int(was_restored)
        kept.append(item)

    new_items = [*head, *kept]
    stats = ContextStats(
        items_before=len(items), items_after=len(new_items),
        chars_before=chars_before, chars_after=sum(_item_chars(i) for i in new_items),
        dropped=dropped, truncated=truncated, restored=restored,
    )
    if dropped or truncated:
        logger.info("【上下文】裁剪历史 丢弃=%d条 截断=%d条 items %d→%d chars %d→%d",
                    stats.dropped, stats.truncated, stats.items_before, stats.items_after,
                    stats.chars_before, stats.chars_after)
    # 还原数上涨说明这一轮之前发生了打断，是观察截断频率的窗口
    if restored:
        logger.info("【上下文】还原被打断发言 %d条 items→%d chars→%d",
                    stats.restored, stats.items_after, stats.chars_after)
    if not stats.acted:
        return chat_ctx, stats
    return llm.ChatContext(new_items), stats
