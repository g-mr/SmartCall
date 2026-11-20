"""豆包语音 v3 WebSocket 二进制协议编解码。

帧格式（大端序）：
    [4 字节固定头]
      byte0: 高 4 位协议版本(1) | 低 4 位头长(1，单位 4 字节)
      byte1: 高 4 位消息类型 | 低 4 位 flags(0b0100 表示携带 event 编号)
      byte2: 高 4 位序列化方式(1=JSON) | 低 4 位压缩方式(0=不压缩)
      byte3: 保留
    [4 字节 event 编号]（flags 含 0b0100 时存在）
    [4 字节长度 + connect_id/session_id 字符串]（连接级/会话级事件存在）
    [4 字节长度 + payload]（JSON 或音频二进制）

错误帧（消息类型 0b1111）：固定头后是 4 字节错误码 + 4 字节长度 + payload。
"""

from __future__ import annotations

import json
import struct
from dataclasses import dataclass

# ---- 消息类型（byte1 高 4 位）----
MSG_FULL_CLIENT = 0b0001  # 客户端请求（JSON）
MSG_FULL_SERVER = 0b1001  # 服务端响应（JSON）
MSG_AUDIO_ONLY = 0b1011  # 服务端音频帧（二进制）
MSG_ERROR = 0b1111  # 服务端错误帧


class Event:
    """双向流式 TTS 的 event 编号（客户端 → C，服务端 → S）。"""

    START_CONNECTION = 1  # C: 建立逻辑连接
    FINISH_CONNECTION = 2  # C: 结束逻辑连接
    CONNECTION_STARTED = 50  # S: 建连成功
    CONNECTION_FAILED = 51  # S: 建连失败
    CONNECTION_FINISHED = 52  # S: 连接已结束
    START_SESSION = 100  # C: 创建合成会话
    FINISH_SESSION = 102  # C: 文本送完，等尾部音频
    SESSION_STARTED = 150  # S: 会话就绪，可以送文本
    SESSION_CANCELED = 151  # S: 会话被取消
    SESSION_FINISHED = 152  # S: 会话结束（尾部音频已发完）
    SESSION_FAILED = 153  # S: 会话失败
    TASK_REQUEST = 200  # C: 送入增量文本
    TTS_SENTENCE_START = 350  # S: 一句话开始合成
    TTS_SENTENCE_END = 351  # S: 一句话合成结束
    TTS_RESPONSE = 352  # S: 音频数据帧


# 固定头：版本 1 / 头长 1、FullClientRequest + 带 event、JSON / 不压缩、保留位
_CLIENT_HEADER = bytes([0x11, (MSG_FULL_CLIENT << 4) | 0b0100, 0x10, 0x00])


def _client_frame(event: int, payload: dict, session_id: str | None = None) -> bytes:
    """组装一个客户端帧；会话级事件（100/102/200）必须带 session_id。"""
    frame = bytearray(_CLIENT_HEADER)
    frame += struct.pack(">i", event)
    if session_id is not None:
        sid = session_id.encode()
        frame += struct.pack(">I", len(sid)) + sid
    body = json.dumps(payload, ensure_ascii=False).encode()
    frame += struct.pack(">I", len(body)) + body
    return bytes(frame)


def start_connection_frame() -> bytes:
    return _client_frame(Event.START_CONNECTION, {})


def finish_connection_frame() -> bytes:
    return _client_frame(Event.FINISH_CONNECTION, {})


def start_session_frame(session_id: str, req_params: dict) -> bytes:
    payload = {"event": Event.START_SESSION, "req_params": req_params}
    return _client_frame(Event.START_SESSION, payload, session_id)


def task_request_frame(session_id: str, text: str) -> bytes:
    payload = {"event": Event.TASK_REQUEST, "req_params": {"text": text}}
    return _client_frame(Event.TASK_REQUEST, payload, session_id)


def finish_session_frame(session_id: str) -> bytes:
    return _client_frame(Event.FINISH_SESSION, {}, session_id)


@dataclass
class ServerFrame:
    """解析后的服务端帧。"""

    msg_type: int
    event: int | None  # 错误帧无 event
    session_id: str | None  # 连接级事件时为 connect_id
    error_code: int  # 仅错误帧有效
    payload: bytes  # 音频帧为 PCM 数据，其余为 JSON

    @property
    def is_audio(self) -> bool:
        return self.msg_type == MSG_AUDIO_ONLY and self.event == Event.TTS_RESPONSE

    def payload_text(self) -> str:
        """payload 按 JSON 文本解码（用于日志/错误信息）。"""
        try:
            return self.payload.decode("utf-8", errors="replace")
        except Exception:
            return repr(self.payload)


def parse_server_frame(data: bytes) -> ServerFrame:
    """解析服务端帧；不认识的字段容错跳过，避免服务端加字段导致崩溃。"""
    if len(data) < 4:
        raise ValueError(f"帧长度不足 4 字节：{data!r}")
    header_size = (data[0] & 0x0F) * 4
    msg_type = data[1] >> 4
    flags = data[1] & 0x0F
    off = header_size

    if msg_type == MSG_ERROR:
        # 错误帧：4 字节错误码 + payload
        (code,) = struct.unpack_from(">I", data, off)
        off += 4
        (size,) = struct.unpack_from(">I", data, off)
        off += 4
        return ServerFrame(msg_type, None, None, code, data[off : off + size])

    event: int | None = None
    session_id: str | None = None
    if flags & 0b0100:
        (event,) = struct.unpack_from(">i", data, off)
        off += 4
        # 连接级（50~52）带 connect_id，会话级（>=100）带 session_id
        if event >= Event.CONNECTION_STARTED:
            (sid_len,) = struct.unpack_from(">I", data, off)
            off += 4
            session_id = data[off : off + sid_len].decode("utf-8", errors="replace")
            off += sid_len

    (size,) = struct.unpack_from(">I", data, off)
    off += 4
    return ServerFrame(msg_type, event, session_id, 0, data[off : off + size])
