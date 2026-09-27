"""协议层：百炼 Qwen-TTS Realtime 事件常量与服务端事件构造器。

严格对齐 ``DashScopeQwenTtsClient`` 里 ``QwenTtsRealtimeCallback.onEvent(JsonObject)`` 的读取路径
（该回调基于 DashScope SDK ``QwenTtsRealtime``）：

* Java 侧只 ``switch(type)``，真正关心的服务端事件仅两个：
  ``response.audio.delta``（读 **``delta``** 字段 → Base64 解码 → 写 OutputStream）与
  ``response.done``（关闭输出流、``future.complete``、释放信号量、countDown）；
  其余 ``session.created`` / ``error`` / ``session.finished`` 用于日志与排空 latch。
* ``response.audio.delta`` 的音频字段名必须是 **``delta``**（不是 ``audio``、不是 ``data``），
  这是 Java 侧 ``getString(message, "delta")`` 硬编码读取的键，写错则有声无字/无声。
* ``response.done`` 每次合成**有且仅有一次**：Java 用它 countDown ``completionLatch``，
  缺失会导致 ``process()`` 一直等到 5s 超时。
* ``session.created`` 携带 ``session.id``，与百炼真实服务端一致，规避 SDK 内部取 id 的潜在 NPE。

上行（Java → 适配层）客户端事件由 DashScope SDK 生成：
``session.update`` / ``input_text_buffer.append``（文本在 ``text`` 字段）/
``input_text_buffer.commit`` / ``input_text_buffer.clear`` / ``session.finish``。
"""

from __future__ import annotations

import time
import uuid
from typing import Any, Dict, List, Optional

# ─────────────────────────── 客户端事件（Java → 适配层） ───────────────────────────

SESSION_UPDATE = "session.update"
SESSION_FINISH = "session.finish"
TEXT_APPEND = "input_text_buffer.append"
TEXT_COMMIT = "input_text_buffer.commit"
TEXT_CLEAR = "input_text_buffer.clear"

# ─────────────────────────── 服务端事件（适配层 → Java） ───────────────────────────

SESSION_CREATED = "session.created"
SESSION_UPDATED = "session.updated"
SESSION_FINISHED = "session.finished"
TEXT_COMMITTED = "input_text_buffer.committed"
TEXT_CLEARED = "input_text_buffer.cleared"
RESPONSE_CREATED = "response.created"
RESPONSE_OUTPUT_ITEM_ADDED = "response.output_item.added"
RESPONSE_CONTENT_PART_ADDED = "response.content_part.added"
RESPONSE_AUDIO_DELTA = "response.audio.delta"
RESPONSE_AUDIO_DONE = "response.audio.done"
RESPONSE_CONTENT_PART_DONE = "response.content_part.done"
RESPONSE_OUTPUT_ITEM_DONE = "response.output_item.done"
RESPONSE_DONE = "response.done"
ERROR = "error"


def new_session_id() -> str:
    """会话标识（与百炼真实服务端一致，携带于 session.created）"""
    return "sess_" + uuid.uuid4().hex


def new_response_id() -> str:
    return "resp_" + uuid.uuid4().hex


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


def text_committed(item_id: str) -> Dict[str, Any]:
    evt = _base(TEXT_COMMITTED)
    evt["item_id"] = item_id
    return evt


def text_cleared() -> Dict[str, Any]:
    return _base(TEXT_CLEARED)


# ─────────────────────────── 响应级事件 ───────────────────────────


def response_created(response_id: str, session_id: str) -> Dict[str, Any]:
    evt = _base(RESPONSE_CREATED)
    evt["response"] = {"id": response_id, "session_id": session_id, "status": "in_progress", "output": []}
    return evt


def response_output_item_added(response_id: str, item_id: str, output_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_OUTPUT_ITEM_ADDED)
    evt["response_id"] = response_id
    evt["output_index"] = output_index
    evt["item"] = {"id": item_id, "type": "message", "role": "assistant", "status": "in_progress", "content": []}
    return evt


def response_content_part_added(response_id: str, item_id: str, output_index: int = 0,
                                content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_CONTENT_PART_ADDED)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["part"] = {"type": "audio", "audio": ""}
    return evt


def response_audio_delta(response_id: str, item_id: str, delta_b64: str,
                         output_index: int = 0, content_index: int = 0) -> Dict[str, Any]:
    """音频增量事件（Java 侧读 ``delta`` → Base64 解码 → 写 OutputStream）。

    ⚠ 字段名必须是 ``delta``，值为**裸 PCM16** 的 Base64（不是 WAV、不是 data URL）。
    """
    evt = _base(RESPONSE_AUDIO_DELTA)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["delta"] = delta_b64
    return evt


def response_audio_done(response_id: str, item_id: str, output_index: int = 0,
                        content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_AUDIO_DONE)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    return evt


def response_content_part_done(response_id: str, item_id: str, output_index: int = 0,
                               content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_CONTENT_PART_DONE)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["part"] = {"type": "audio", "audio": ""}
    return evt


def response_output_item_done(response_id: str, item_id: str, output_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_OUTPUT_ITEM_DONE)
    evt["response_id"] = response_id
    evt["output_index"] = output_index
    evt["item"] = {"id": item_id, "type": "message", "role": "assistant", "status": "completed", "content": []}
    return evt


def response_done(response_id: str, session_id: str, audio_ms: int = 0) -> Dict[str, Any]:
    """响应完成事件（Java 侧据此 closeOutput + future.complete + 释放信号量 + countDown）。

    每次合成有且仅有一次。``output`` 结构与百炼真实服务端保持一致，便于 SDK 内部解析。
    """
    evt = _base(RESPONSE_DONE)
    evt["response"] = {
        "id": response_id,
        "session_id": session_id,
        "status": "completed",
        "output": [{
            "type": "message",
            "role": "assistant",
            "content": [{"type": "audio", "audio": {"expires_at": 0, "duration_ms": audio_ms}}],
        }],
    }
    return evt


def error(code: str, message: str, param: Optional[str] = None,
          err_type: str = "server_error") -> Dict[str, Any]:
    evt = _base(ERROR)
    payload: Dict[str, Any] = {"type": err_type, "code": code, "message": message}
    if param is not None:
        payload["param"] = param
    evt["error"] = payload
    return evt


def event_types() -> List[str]:
    """全部服务端事件类型（供自检/文档比对）"""
    return [
        SESSION_CREATED, SESSION_UPDATED, SESSION_FINISHED, TEXT_COMMITTED, TEXT_CLEARED,
        RESPONSE_CREATED, RESPONSE_OUTPUT_ITEM_ADDED, RESPONSE_CONTENT_PART_ADDED,
        RESPONSE_AUDIO_DELTA, RESPONSE_AUDIO_DONE, RESPONSE_CONTENT_PART_DONE,
        RESPONSE_OUTPUT_ITEM_DONE, RESPONSE_DONE, ERROR,
    ]
