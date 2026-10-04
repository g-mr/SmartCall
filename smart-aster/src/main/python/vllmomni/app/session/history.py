"""多模态对话历史（Chat Completions messages 形态）。

要点：

* **当前轮始终携带用户音频**：Qwen3-Omni 原生理解语音（韵律/情绪/口音），这是端对端方案的价值所在；
* **历史轮次自动压缩**：一旦转写到达且 ``history.keep_user_audio=false``，旧轮次的音频片段
  就地替换为转写文本，Base64 音频随即可被 GC 回收，避免长通话 prefill 成本与内存无界增长；
* **裁剪按轮次组进行**：以每条 ``user`` 消息为组起点整体丢弃最旧组，
  保证 ``assistant.tool_calls`` 与其后的 ``tool`` 结果永不被拆散（拆开会导致推理侧 400）。
"""

from __future__ import annotations

import logging
from dataclasses import dataclass
from typing import Any, Dict, List, Optional

from ..config import HistoryConfig

log = logging.getLogger("v3ws.history")

# 内部标记键，构建请求前必须剥离
PRIVATE_KEYS = ("_transcript", "_has_audio")

# assistant 文本入历史的字符上限。正常口语回复不过数百字，远超该阈值几乎必然是
# Base64 音频/脏数据误入文本载体（如上游漏发 modality），一旦入历史会让下一轮 prompt
# token 呈数量级膨胀并撑爆模型上下文上限（实测 65536）导致 400、会话终止，故直接丢弃兜底。
_MAX_ASSISTANT_TEXT_CHARS = 4000


@dataclass
class ToolCallRecord:
    """一次工具调用（用于回填 assistant.tool_calls 历史）"""

    call_id: str
    name: str
    arguments: str


class ConversationHistory:
    """单连接独占的对话历史（非线程安全，仅在事件循环内访问）"""

    def __init__(self, cfg: HistoryConfig) -> None:
        self._cfg = cfg
        self._messages: List[Dict[str, Any]] = []

    # ─────────────────────────── 写入 ───────────────────────────

    def add_user_audio(self, audio_part: Dict[str, Any], transcript: Optional[str] = None) -> None:
        """新增用户语音轮次；transcript 为 None 表示转写尚未到达（到达后可再补写）"""
        self._messages.append({"role": "user", "content": [audio_part], "_transcript": transcript, "_has_audio": True})

    def add_user_text(self, text: str) -> None:
        if text:
            self._messages.append({"role": "user", "content": text})

    def set_last_user_transcript(self, transcript: str) -> None:
        """转写晚于响应到达时补写（供后续轮次压缩使用）"""
        for message in reversed(self._messages):
            if message.get("role") == "user" and message.get("_has_audio"):
                message["_transcript"] = transcript
                return

    def last_user_transcript(self) -> str:
        """最新一个用户语音轮次的转写文本（未到达则为空串）

        当前轮的 ``content`` 仍是音频部分（``_compact_old_audio`` 只压缩旧轮），
        故 ``TurnRequest.last_user_text`` 拿不到本轮转写；此方法直接读私有字段，
        供日志诊断与 mock 后端驱动确定性的工具调用联调使用。
        """
        for message in reversed(self._messages):
            if message.get("role") == "user" and message.get("_has_audio"):
                transcript = message.get("_transcript")
                return str(transcript) if isinstance(transcript, str) else ""
        return ""

    def add_assistant_text(self, text: str) -> None:
        if not (text and text.strip()):
            return
        cleaned = text.strip()
        # 防御性上限：异常超长文本（疑似 Base64 音频/脏数据）不入历史，避免污染上下文致 token 超限
        if len(cleaned) > _MAX_ASSISTANT_TEXT_CHARS:
            log.warning("[v3ws] assistant 文本异常超长(%d字 > %d), 疑似音频/脏数据误入, 已丢弃不入历史以护上下文",
                        len(cleaned), _MAX_ASSISTANT_TEXT_CHARS)
            return
        self._messages.append({"role": "assistant", "content": cleaned})

    def add_assistant_tool_calls(self, calls: List[ToolCallRecord]) -> None:
        if not calls:
            return
        self._messages.append(
            {
                "role": "assistant",
                "content": None,
                "tool_calls": [
                    {"id": c.call_id, "type": "function", "function": {"name": c.name, "arguments": c.arguments}}
                    for c in calls
                ],
            }
        )

    def add_tool_result(self, call_id: str, output: str, name: Optional[str] = None) -> None:
        message: Dict[str, Any] = {"role": "tool", "tool_call_id": call_id, "content": output or ""}
        if name:
            message["name"] = name
        self._messages.append(message)

    def clear(self) -> None:
        self._messages.clear()

    def __len__(self) -> int:
        return len(self._messages)

    @property
    def messages(self) -> List[Dict[str, Any]]:
        return self._messages

    # ─────────────────────────── 构建请求 ───────────────────────────

    def build(self, system_prompt: str, extra_instructions: Optional[str] = None) -> List[Dict[str, Any]]:
        """构建下发推理服务的 messages：压缩历史音频 → 裁剪轮次 → 前置 system"""
        self._compact_old_audio()
        trimmed = self._trim(self._messages)
        out: List[Dict[str, Any]] = []
        if system_prompt and system_prompt.strip():
            out.append({"role": "system", "content": system_prompt.strip()})
        for message in trimmed:
            out.append({k: v for k, v in message.items() if k not in PRIVATE_KEYS})
        if extra_instructions and extra_instructions.strip():
            # 指令驱动轮次：以追加于末尾的 system 消息实现单轮覆写。
            # 位置贴近生成点，指令遵循度最高，且不污染持久历史
            out.append({"role": "system", "content": extra_instructions.strip()})
        return out

    def _compact_old_audio(self) -> None:
        """把非最新一轮的用户音频替换为转写文本（就地修改，释放大对象）"""
        if self._cfg.keep_user_audio:
            return
        last_user_index = max(
            (i for i, m in enumerate(self._messages) if m.get("role") == "user" and m.get("_has_audio")),
            default=-1,
        )
        for index, message in enumerate(self._messages):
            if index >= last_user_index or not message.get("_has_audio"):
                continue
            transcript = message.get("_transcript")
            text = transcript if isinstance(transcript, str) and transcript.strip() else self._cfg.user_audio_fallback_text
            message["content"] = text
            message.pop("_has_audio", None)

    def _trim(self, messages: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
        """按轮次组裁剪到 max_turns，保证工具调用与结果不被拆散"""
        max_turns = max(1, self._cfg.max_turns)
        groups: List[List[Dict[str, Any]]] = []
        for message in messages:
            if message.get("role") == "user" or not groups:
                groups.append([message])
            else:
                groups[-1].append(message)
        if len(groups) > max_turns:
            dropped = len(groups) - max_turns
            groups = groups[dropped:]
            log.debug("[v3ws] 历史轮次超限, 丢弃最旧 %d 组, 保留 %d 组", dropped, len(groups))
        return [m for group in groups for m in group]

    # ─────────────────────────── 诊断 ───────────────────────────

    def audio_bytes(self) -> int:
        """当前历史中仍持有的音频片段字节数（内存占用诊断）"""
        total = 0
        for message in self._messages:
            if not message.get("_has_audio"):
                continue
            content = message.get("content")
            if isinstance(content, list):
                for part in content:
                    if isinstance(part, dict):
                        payload = part.get("input_audio") or part.get("audio_url") or {}
                        raw = payload.get("data") or payload.get("url") or ""
                        total += len(raw) if isinstance(raw, str) else 0
        return total
