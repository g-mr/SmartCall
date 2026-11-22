"""将 Java 响应身份绑定到 SDK SpeechHandle，覆盖先推测、后授权的时序。"""

import asyncio
from dataclasses import dataclass, field
from typing import Any

from livekit.agents import llm
# 使用锁定 SDK 的节点句柄和文本匹配规则，确保 Python 与 SDK 采纳同一个候选。
from livekit.agents.voice.agent_activity import _SpeechHandleContextVar, _transcripts_equivalent
from livekit.agents.voice.speech_handle import SpeechHandle


@dataclass
class ResponseScope:
    snapshot_id: str
    generation: int
    response_id: str | None = None
    req_id: str | None = None
    utterance_id: str | None = None
    turn_seq: int = 0
    handle_id: str | None = None
    input_text: str = ""
    final_transcript_at: float | None = None  # perf_counter；与 SDK 的语音锚点独立
    playback_started: bool = False
    finished: bool = False
    generated_text: str | None = None
    closing_text: str | None = None
    gate: Any = None
    released: asyncio.Event = field(default_factory=asyncio.Event)
    settled: asyncio.Event = field(default_factory=asyncio.Event)


class ResponseTracker:
    def __init__(self) -> None:
        self._speeches: dict[str, ResponseScope] = {}
        self._handles: dict[str, Any] = {}
        self._inputs: dict[str, ResponseScope] = {}
        self._interrupted_text: dict[str, str] = {}
        self.candidate: ResponseScope | None = None
        self.emitting: ResponseScope | None = None

    def register(self, handle: Any, snapshot_id: str, generation: int) -> ResponseScope:
        scope = self.emitting or ResponseScope(snapshot_id, generation)
        scope.handle_id = handle.id
        self._speeches[handle.id] = scope
        self._handles[handle.id] = handle
        return scope

    def current(self) -> ResponseScope | None:
        return self.for_handle(self.current_handle())

    @staticmethod
    def current_handle() -> SpeechHandle | None:
        return _SpeechHandleContextVar.get(None)

    def for_handle(self, handle: Any) -> ResponseScope | None:
        return self._speeches.get(handle.id) if handle is not None else None

    def enter_llm(self, chat_ctx: llm.ChatContext) -> ResponseScope | None:
        handle = self.current_handle()
        if handle is None:
            return None
        scope = self._speeches.get(handle.id)
        if scope is None:
            return None
        user = next((it for it in reversed(chat_ctx.items)
                     if isinstance(it, llm.ChatMessage) and it.role == "user"), None)
        if user is not None and scope.response_id is None:
            # 未抢先生成，或 SDK 因最终转写改变而重新生成：按消息 ID 采纳本轮身份。
            scope = self._inputs.get(user.id, scope)
            scope.handle_id = handle.id
            scope.input_text = user.raw_text_content or ""
            self._speeches[handle.id] = scope
        if scope.response_id is None:
            self.candidate = scope
        return scope

    def prepare_user(self, message: llm.ChatMessage, *, snapshot_id: str, generation: int,
                     response_id: str, req_id: str, utterance_id: str) -> ResponseScope:
        scope = self.candidate
        if (scope is None or scope.finished or scope.response_id is not None
                or scope.snapshot_id != snapshot_id or scope.generation != generation
                or not _transcripts_equivalent(scope.input_text, message.raw_text_content)):
            scope = ResponseScope(snapshot_id, generation)
        scope.response_id, scope.req_id, scope.utterance_id = response_id, req_id, utterance_id
        # ChatMessage.id 是最终输入的稳定标识；兼容纯控制逻辑测试的简化消息。
        message_id = getattr(message, "id", None)
        if message_id:
            self._inputs[message_id] = scope
            while len(self._inputs) > 128:
                del self._inputs[next(iter(self._inputs))]
        self.candidate = None
        return scope

    def finish(self, handle: Any) -> ResponseScope | None:
        scope = self._speeches.pop(handle.id, None)
        self._handles.pop(handle.id, None)
        # 未采纳／被 SDK 替换的候选不得上报 response.done，避免清掉正在生成的响应。
        if scope is None or scope.handle_id != handle.id:
            return None
        if scope.req_id is not None and not handle.scheduled:
            # Java 门控已关联本轮，SDK 可能因上下文／工具变化弃用候选，并由新句柄接手。
            # 留下授权和 responseId 给最终消息 ID 关联的下一次生成。
            return None
        scope.finished = True
        return scope if scope.response_id is not None else None

    def on_assistant_message(self, item: llm.ChatMessage) -> None:
        handle = self.current_handle()
        scope = self.for_handle(handle)
        if scope is None or scope.handle_id != handle.id:
            return
        generated, scope.generated_text = scope.generated_text, None
        if item.interrupted and generated and generated != item.text_content:
            self.remember_interrupted_text(item.id, generated)

    def remember_interrupted_text(self, message_id: str, text: str) -> None:
        self._interrupted_text[message_id] = text
        if len(self._interrupted_text) > 128:
            del self._interrupted_text[next(iter(self._interrupted_text))]

    def full_text_for(self, item: Any) -> str | None:
        """发给模型前还原被打断的 assistant 发言；无需还原时返回 ``None``。

        SDK 按 TTS 播放进度截断了 ``chat_ctx`` 里的文本，而 ``interrupted`` 标记不会进
        请求体，模型只看到"自己说了半句就停"并照着模仿。这里把完整生成文本换回去。
        """
        if not isinstance(item, llm.ChatMessage) or not item.interrupted:
            return None
        full = self._interrupted_text.get(item.id)
        if not full or full == (item.text_content or ""):
            return None
        return full

    def reply_text(self, handle: Any, scope: ResponseScope | None) -> str:
        """本轮 AI 回复的完整生成文本；被打断的片段按记录的全文还原。

        留档与通话明细都用它：按已播片段入账会让下一轮恢复出来的历史缺半句，模型
        接着模仿这半句，回复越说越短。
        """
        messages = _assistant_messages(handle)
        if not messages:
            # SDK 还没把消息提交进 chat_items（例如系统播报刚起）：用本轮已生成的文本。
            return scope.generated_text if scope is not None and scope.generated_text else ""
        return "".join(self._interrupted_text.get(item.id) or item.text_content or ""
                       for item in messages)

    def invalidate(self) -> None:
        self.candidate = None
        for scope in (*self._speeches.values(), *self._inputs.values()):
            scope.settled.set()
        self._inputs.clear()
        # 即使 LLM 已经读完，预合成的 TTS／工具任务仍可能在等授权。
        for handle in list(self._handles.values()):
            handle.interrupt(force=True)

    def cancel_candidate(self, reason: str) -> None:
        scope, self.candidate = self.candidate, None
        if scope is not None:
            self.cancel_response(scope, reason)

    def cancel_response(self, scope: ResponseScope, reason: str) -> None:
        if scope.gate is not None:
            scope.gate.cancel(reason)
        scope.settled.set()
        handle = self._handles.get(scope.handle_id)
        if handle is not None:
            handle.interrupt(force=True)

    def cancel_by_id(self, response_id: str, reason: str) -> None:
        for scope in self._speeches.values():
            if scope.response_id == response_id:
                self.cancel_response(scope, reason)
                return


def _assistant_messages(handle: Any) -> list[llm.ChatMessage]:
    return [item for item in handle.chat_items if isinstance(item, llm.ChatMessage) and item.role == "assistant"]
