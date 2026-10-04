"""协议层：事件常量、标识生成与服务端事件构造器。

严格对齐 ``BailianRealtimeOmniV3Session.dispatch()`` 与 DashScope Java SDK
``OmniRealtimeConversation.onMessage()`` 的读取路径：

* ``session.created`` / ``response.created`` 必须携带 ``session.id`` / ``response.id``，
  否则 SDK 在 ``onMessage`` 中取值会抛 NPE 并中断 WebSocket 读线程；
* 下行音频字段名为 ``delta``（Base64 PCM16），非 vLLM-Omni 原生 realtime 的 ``audio``；
* 无活跃响应时收到 ``response.cancel`` 必须回 ``error`` 且
  ``error.param=response.cancel`` / ``error.code=invalid_value``，
  Java 侧 ``isBenignCancelError`` 依赖该组合识别良性竞态。
"""

from __future__ import annotations

import time
import uuid
from typing import Any, Dict, List, Optional

# ─────────────────────────── 客户端事件（Java → 适配层） ───────────────────────────

SESSION_UPDATE = "session.update"
SESSION_FINISH = "session.finish"
AUDIO_APPEND = "input_audio_buffer.append"
AUDIO_COMMIT = "input_audio_buffer.commit"
AUDIO_CLEAR = "input_audio_buffer.clear"
ITEM_CREATE = "conversation.item.create"
RESPONSE_CREATE = "response.create"
RESPONSE_CANCEL = "response.cancel"

# ─────────────────────────── 服务端事件（适配层 → Java） ───────────────────────────

SESSION_CREATED = "session.created"
SESSION_UPDATED = "session.updated"
SESSION_FINISHED = "session.finished"
SPEECH_STARTED = "input_audio_buffer.speech_started"
SPEECH_STOPPED = "input_audio_buffer.speech_stopped"
AUDIO_COMMITTED = "input_audio_buffer.committed"
ITEM_CREATED = "conversation.item.created"
INPUT_TRANSCRIPTION_COMPLETED = "conversation.item.input_audio_transcription.completed"
RESPONSE_CREATED = "response.created"
RESPONSE_AUDIO_DELTA = "response.audio.delta"
RESPONSE_AUDIO_DONE = "response.audio.done"
RESPONSE_AUDIO_TRANSCRIPT_DELTA = "response.audio_transcript.delta"
RESPONSE_AUDIO_TRANSCRIPT_DONE = "response.audio_transcript.done"
RESPONSE_TEXT_DONE = "response.text.done"
RESPONSE_FUNCTION_CALL_ARGS_DELTA = "response.function_call_arguments.delta"
RESPONSE_FUNCTION_CALL_ARGS_DONE = "response.function_call_arguments.done"
RESPONSE_DONE = "response.done"
ERROR = "error"

# ─────────────────────────── 响应状态 ───────────────────────────

STATUS_COMPLETED = "completed"
STATUS_CANCELLED = "cancelled"
STATUS_FAILED = "failed"
STATUS_INCOMPLETE = "incomplete"

MODALITIES = ("text", "audio")


def new_session_id() -> str:
    """会话标识（SDK 从 session.created 读取，缺失会 NPE）"""
    return "sess_" + uuid.uuid4().hex


def new_response_id() -> str:
    """响应标识（SDK 从 response.created 读取，缺失会 NPE）"""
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


def item_created(item: Dict[str, Any]) -> Dict[str, Any]:
    evt = _base(ITEM_CREATED)
    evt["item"] = item
    return evt


def input_transcription_completed(item_id: str, transcript: str, content_index: int = 0) -> Dict[str, Any]:
    evt = _base(INPUT_TRANSCRIPTION_COMPLETED)
    evt["item_id"] = item_id
    evt["content_index"] = content_index
    evt["transcript"] = transcript
    return evt


# ─────────────────────────── 响应级事件 ───────────────────────────


def response_obj(
    response_id: str,
    status: str,
    output: Optional[List[Dict[str, Any]]] = None,
    modalities: Optional[List[str]] = None,
    instructions: Optional[str] = None,
    usage: Optional[Dict[str, Any]] = None,
    status_details: Optional[Dict[str, Any]] = None,
) -> Dict[str, Any]:
    """构造 response 对象：``status`` 非 completed 即被 Java 判定为截断"""
    resp: Dict[str, Any] = {
        "id": response_id,
        "object": "realtime.response",
        "created_at": now_ms() // 1000,
        "status": status,
        "modalities": list(modalities or MODALITIES),
        "output": output or [],
        "output_audio_format": "pcm",
    }
    if instructions is not None:
        resp["instructions"] = instructions
    if status_details is not None:
        resp["status_details"] = status_details
    if usage is not None:
        resp["usage"] = usage
    return resp


def response_created(response: Dict[str, Any]) -> Dict[str, Any]:
    evt = _base(RESPONSE_CREATED)
    evt["response"] = response
    return evt


def response_done(response: Dict[str, Any]) -> Dict[str, Any]:
    evt = _base(RESPONSE_DONE)
    evt["response"] = response
    return evt


def audio_delta(response_id: str, item_id: str, delta_b64: str, output_index: int = 0, content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_AUDIO_DELTA)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["delta"] = delta_b64
    return evt


def audio_done(response_id: str, item_id: str, output_index: int = 0, content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_AUDIO_DONE)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    return evt


def audio_transcript_delta(response_id: str, item_id: str, delta: str, output_index: int = 0, content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_AUDIO_TRANSCRIPT_DELTA)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["delta"] = delta
    return evt


def audio_transcript_done(response_id: str, item_id: str, transcript: str, output_index: int = 0, content_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_AUDIO_TRANSCRIPT_DONE)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["content_index"] = content_index
    evt["transcript"] = transcript
    return evt


def function_call_args_delta(response_id: str, item_id: str, call_id: str, delta: str, output_index: int = 0) -> Dict[str, Any]:
    evt = _base(RESPONSE_FUNCTION_CALL_ARGS_DELTA)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["call_id"] = call_id
    evt["delta"] = delta
    return evt


def function_call_args_done(
    response_id: str, item_id: str, call_id: str, name: str, arguments: str, output_index: int = 0
) -> Dict[str, Any]:
    """Java 侧据此构造 FunctionCallRequest（call_id / name / arguments 三字段必需）"""
    evt = _base(RESPONSE_FUNCTION_CALL_ARGS_DONE)
    evt["response_id"] = response_id
    evt["item_id"] = item_id
    evt["output_index"] = output_index
    evt["call_id"] = call_id
    evt["name"] = name
    evt["arguments"] = arguments
    return evt


def error(code: str, message: str, param: Optional[str] = None, err_type: str = "invalid_request_error") -> Dict[str, Any]:
    evt = _base(ERROR)
    payload: Dict[str, Any] = {"type": err_type, "code": code, "message": message}
    if param is not None:
        payload["param"] = param
    evt["error"] = payload
    return evt


def benign_cancel_error() -> Dict[str, Any]:
    """无活跃响应时拒绝 response.cancel 的良性错误（Java isBenignCancelError 契约）"""
    return error(
        code="invalid_value",
        message="Response cannot be cancelled: there is no active response.",
        param="response.cancel",
    )
