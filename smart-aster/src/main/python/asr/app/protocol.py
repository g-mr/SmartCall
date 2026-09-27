"""协议层：百炼 Omni Realtime **语音识别**事件常量与服务端事件构造器。

严格对齐 ``DashScopeQwenAsrClient`` 里 ``OmniRealtimeCallback.onEvent(JsonObject)`` 的读取路径
（该回调基于 DashScope SDK ``OmniRealtimeConversation``）：

* ``session.created`` / ``session.updated`` 必须携带 ``session.id``，否则 SDK 内部
  ``onMessage`` 取 ``session.id`` 会抛 NPE 并中断 WebSocket 读线程；
* Java 侧只 ``switch(type)``，关心的服务端事件为：
  ``input_audio_buffer.speech_started`` /
  ``conversation.item.input_audio_transcription.text``（含 ``text`` 与 ``stash``）/
  ``conversation.item.input_audio_transcription.completed``（含 ``transcript``）/
  ``conversation.item.input_audio_transcription.failed`` /
  ``error`` / ``session.finished``；其余（``session.created`` 等）走 default 忽略。
* ``.completed`` 的 ``transcript`` 是 Java 侧判定一句话识别结束、写入 MESSAGE 缓冲的唯一依据，
  缺失将导致 ``process()`` 一直等到超时。

上行（Java → 适配层）客户端事件由 DashScope SDK 生成，字段名遵循 OpenAI Realtime 约定：
``session.update`` / ``session.finish`` / ``input_audio_buffer.append``（音频在 ``audio`` 字段，
Base64 PCM）/ ``input_audio_buffer.commit`` / ``input_audio_buffer.clear``。
"""

from __future__ import annotations

import time
import uuid
from typing import Any, Dict, Optional

# ─────────────────────────── 客户端事件（Java → 适配层） ───────────────────────────

SESSION_UPDATE = "session.update"
SESSION_FINISH = "session.finish"
AUDIO_APPEND = "input_audio_buffer.append"
AUDIO_COMMIT = "input_audio_buffer.commit"
AUDIO_CLEAR = "input_audio_buffer.clear"

# ─────────────────────────── 服务端事件（适配层 → Java） ───────────────────────────

SESSION_CREATED = "session.created"
SESSION_UPDATED = "session.updated"
SESSION_FINISHED = "session.finished"
SPEECH_STARTED = "input_audio_buffer.speech_started"
SPEECH_STOPPED = "input_audio_buffer.speech_stopped"
AUDIO_COMMITTED = "input_audio_buffer.committed"
TRANSCRIPTION_TEXT = "conversation.item.input_audio_transcription.text"
TRANSCRIPTION_COMPLETED = "conversation.item.input_audio_transcription.completed"
TRANSCRIPTION_FAILED = "conversation.item.input_audio_transcription.failed"
ERROR = "error"


def new_session_id() -> str:
    """会话标识（SDK 从 session.created 读取，缺失会 NPE）"""
    return "sess_" + uuid.uuid4().hex


def new_item_id() -> str:
    return "item_" + uuid.uuid4().hex


def new_event_id() -> str:
    return "event_" + uuid.uuid4().hex


def now_ms() -> int:
    return int(time.time() * 1000)


def _base(event_type: str, event_id: Optional[str] = None) -> Dict[str, Any]:
    return {"event_id": event_id or new_event_id(), "type": event_type}


# ─────────────────────────── 会话级事件 ───────────────────────────


def session_created(session: Dict[str, Any]) -> Dict[str, Any]:
    evt = _base(SESSION_CREATED)
    evt["session"] = session
    return evt


def session_updated(session: Dict[str, Any]) -> Dict[str, Any]:
    evt = _base(SESSION_UPDATED)
    evt["session"] = session
    return evt


def session_finished() -> Dict[str, Any]:
    return _base(SESSION_FINISHED)


def speech_started(item_id: str, audio_start_ms: int) -> Dict[str, Any]:
    evt = _base(SPEECH_STARTED)
    evt["audio_start_ms"] = audio_start_ms
    evt["item_id"] = item_id
    return evt


def speech_stopped(item_id: str, audio_end_ms: int) -> Dict[str, Any]:
    evt = _base(SPEECH_STOPPED)
    evt["audio_end_ms"] = audio_end_ms
    evt["item_id"] = item_id
    return evt


def audio_committed(item_id: str, previous_id: Optional[str] = None) -> Dict[str, Any]:
    evt = _base(AUDIO_COMMITTED)
    evt["item_id"] = item_id
    evt["previous_item_id"] = previous_id
    return evt


# ─────────────────────────── 转写事件 ───────────────────────────


def transcription_text(item_id: str, text: str = "", stash: str = "") -> Dict[str, Any]:
    """实时预览事件。

    Java 侧读取语义：``text`` = 已确认前缀，``stash`` = 临时后缀；``stash`` 非空时会喂给
    ``dataReference``（打断/关键字检测）。适配层用 Qwen3-ASR 对进行中的语音段做中间转写，
    把整段预览放进 ``stash``、``text`` 留空，即可让 Java 侧的打断检测生效。
    """
    evt = _base(TRANSCRIPTION_TEXT)
    evt["item_id"] = item_id
    evt["text"] = text
    evt["stash"] = stash
    return evt


def transcription_completed(item_id: str, transcript: str, content_index: int = 0) -> Dict[str, Any]:
    """一句话识别完成事件（Java 侧据此写入 MESSAGE 并置 COMPLETE）"""
    evt = _base(TRANSCRIPTION_COMPLETED)
    evt["item_id"] = item_id
    evt["content_index"] = content_index
    evt["transcript"] = transcript
    return evt


def transcription_failed(item_id: str, message: str) -> Dict[str, Any]:
    """识别失败事件（Java 侧置 ERROR 并 countDown completionLatch）"""
    evt = _base(TRANSCRIPTION_FAILED)
    evt["item_id"] = item_id
    evt["message"] = message
    return evt


def error(code: str, message: str, param: Optional[str] = None, err_type: str = "invalid_request_error") -> Dict[str, Any]:
    evt = _base(ERROR)
    payload: Dict[str, Any] = {"type": err_type, "code": code, "message": message}
    if param is not None:
        payload["param"] = param
    evt["error"] = payload
    return evt
