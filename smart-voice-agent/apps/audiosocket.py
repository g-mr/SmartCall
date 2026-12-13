"""Asterisk AudioSocket media for a single remote agent job."""

from __future__ import annotations

import asyncio
import errno
import random
import socket
import struct
import time
import uuid
from collections import deque
from collections.abc import Callable
from dataclasses import dataclass, field
from enum import StrEnum

from livekit import rtc
from livekit.agents.voice.io import AudioInput, AudioOutput, AudioOutputCapabilities

from .logging_utils import logger

SAMPLE_RATE = 8000
FRAME_SECONDS = 0.020
FRAME_BYTES = 320
SILENCE = bytes(FRAME_BYTES)
HEADER = struct.Struct(">BH")
TERMINATE, UUID, DTMF, AUDIO, ERROR = 0x00, 0x01, 0x03, 0x10, 0xFF


class CloseReason(StrEnum):
    SUSPEND = "suspend"
    CALLER_EOF = "caller_eof"
    ERROR = "error"


class AudioSocketInput(AudioInput):
    def __init__(self) -> None:
        super().__init__(label="AudioSocket input")
        self._frames: asyncio.Queue[bytes] = asyncio.Queue(100)
        self._attached = asyncio.Event()
        self._generation = 0
        self._next_sample_at = 0.0

    def activate(self) -> None:
        self._next_sample_at = asyncio.get_running_loop().time()
        self._attached.set()

    def deactivate(self) -> None:
        self._generation += 1
        self._attached.clear()
        while not self._frames.empty():
            self._frames.get_nowait()

    def feed(self, payload: bytes) -> None:
        if self._attached.is_set():
            if self._frames.full():
                raise ConnectionError("AudioSocket input queue exhausted")
            self._frames.put_nowait(payload)

    async def __anext__(self) -> rtc.AudioFrame:
        while True:
            await self._attached.wait()
            generation = self._generation
            if not self._frames.empty():
                payload = self._frames.get_nowait()
            else:
                # Wait until a whole frame is missing, after the 40 ms jitter allowance.
                try:
                    async with asyncio.timeout_at(self._next_sample_at + 0.040 + FRAME_SECONDS):
                        payload = await self._frames.get()
                except TimeoutError:
                    payload = SILENCE
            if generation != self._generation:
                # A reader awaiting the old connection can wake on the first new frame.
                # Account for it on the new clock if it is a real frame.
                if payload is SILENCE or not self._attached.is_set():
                    continue
            samples = len(payload) // 2
            self._next_sample_at += samples / SAMPLE_RATE
            return rtc.AudioFrame(payload, SAMPLE_RATE, 1, samples)


@dataclass
class _Segment:
    frames: deque[bytes] = field(default_factory=deque)
    tail: bytes = b""
    flushed: bool = False
    position: float = 0.0


class AudioSocketOutput(AudioOutput):
    def __init__(self) -> None:
        super().__init__(label="AudioSocket output", sample_rate=SAMPLE_RATE,
                         capabilities=AudioOutputCapabilities(pause=True))
        self._segments: deque[_Segment] = deque()
        self._capturing: _Segment | None = None
        self._space = asyncio.Event()
        self._space.set()
        self._queued = 0
        self._generation = 0
        self._paused = False
        self.interruption_hold: Callable[[], str | None] = lambda: None
        self._held_speech_id: str | None = None

    async def capture_frame(self, frame: rtc.AudioFrame) -> None:
        if frame.sample_rate != SAMPLE_RATE or frame.num_channels != 1:
            raise ValueError("AudioSocket output requires 8 kHz mono PCM")
        await super().capture_frame(frame)
        if self._capturing is None:
            self._capturing = _Segment()
            self._segments.append(self._capturing)
        segment = self._capturing
        generation = self._generation
        data = segment.tail + frame.data.cast("B").tobytes()
        segment.tail = b""
        end = len(data) - len(data) % FRAME_BYTES
        for offset in range(0, end, FRAME_BYTES):
            await self._space.wait()
            if generation != self._generation:
                return
            segment.frames.append(data[offset:offset + FRAME_BYTES])
            self._queued += 1
            if self._queued == 50:
                self._space.clear()
        segment.tail = data[end:]

    def flush(self) -> None:
        super().flush()
        if self._capturing is not None:
            self._capturing.flushed = True
            self._capturing = None

    def clear_buffer(self) -> None:
        self._generation += 1
        self.flush()
        self._queued = 0
        self._space.set()
        segments, self._segments = self._segments, deque()
        # Let a woken capture finish registering with the SDK wrappers before settling it.
        if segments:
            asyncio.get_running_loop().call_soon(self._finish_interrupted, segments)

    def _finish_interrupted(self, segments: deque[_Segment]) -> None:
        for segment in segments:
            self.on_playback_finished(playback_position=segment.position, interrupted=True)

    def pause(self) -> None:
        self._paused = True

    def resume(self) -> None:
        self._paused = False

    def send_tick(self, writer: asyncio.StreamWriter, active: bool,
                  render: Callable[[bytes], None]) -> None:
        segment = self._segments[0] if active and not self._paused and self._segments else None
        held_speech_id = self.interruption_hold() if segment is not None else None
        if held_speech_id != self._held_speech_id:
            if held_speech_id is not None:
                logger.info("【AudioSocket】暂缓播报 speech_id=%s at=%.6f", held_speech_id, time.time())
            else:
                logger.info("【AudioSocket】结束暂缓 speech_id=%s at=%.6f", self._held_speech_id, time.time())
            self._held_speech_id = held_speech_id
        if held_speech_id is not None:
            segment = None
        payload = SILENCE
        valid_bytes = 0
        if segment is not None:
            if segment.frames:
                payload = segment.frames.popleft()
                valid_bytes = len(payload)
                self._queued -= 1
                self._space.set()
            elif segment.flushed and segment.tail:
                valid_bytes = len(segment.tail)
                payload = segment.tail.ljust(FRAME_BYTES, b"\0")
                segment.tail = b""
        writer.write(HEADER.pack(AUDIO, FRAME_BYTES) + payload)
        if active:
            render(payload)
        if segment is not None:
            if valid_bytes:
                now = time.time()
                if segment.position == 0:
                    self.on_playback_started(created_at=now)
                duration = valid_bytes / (2 * SAMPLE_RATE)
                self.on_playback_progressed(started_at=now, offset=segment.position, duration=duration)
                segment.position += duration
            if segment.flushed and not (segment.frames or segment.tail):
                self._segments.popleft()
                self.on_playback_finished(playback_position=segment.position, interrupted=False)


class AudioSocket:
    def __init__(self, on_disconnect: Callable[[CloseReason], None]) -> None:
        self.uuid = uuid.uuid4()
        self.input = AudioSocketInput()
        self.output = AudioSocketOutput()
        self.render: Callable[[bytes], None] = lambda _: None
        self.on_dtmf: Callable[[str], None] = lambda _: None
        self._on_disconnect = on_disconnect
        self._server: asyncio.Server | None = None
        self._clients: set[asyncio.Task] = set()
        self._writer: asyncio.StreamWriter | None = None
        self._ready = asyncio.Event()
        self._disconnected = asyncio.Event()
        self._claimed = False
        self._close_reason: CloseReason | None = None

    async def start(self, port_range: range) -> int:
        ports = list(port_range)
        random.shuffle(ports)
        for port in ports:
            try:
                self._server = await asyncio.start_server(
                    self._accept, "0.0.0.0", port, family=socket.AF_INET,
                )
            except OSError as exc:
                if exc.errno != errno.EADDRINUSE:
                    raise
                continue
            return port
        raise OSError(errno.EADDRINUSE, f"No available AudioSocket port in {port_range[0]}-{port_range[-1]}")

    def _accept(self, reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        task = asyncio.create_task(self._serve(reader, writer))
        self._clients.add(task)
        task.add_done_callback(self._clients.discard)

    async def claim(self, timeout: float) -> bool:
        try:
            async with asyncio.timeout(timeout):
                await self._ready.wait()
        except TimeoutError:
            return False
        if self._writer is None or self._writer.is_closing():
            return False
        self._claimed = True
        self.input.activate()
        self.output.resume()
        return True

    @property
    def claimed(self) -> bool:
        return self._claimed and self._writer is not None and not self._writer.is_closing()

    async def disconnect(self, reason: CloseReason) -> None:
        if self._writer is not None:
            self._close_reason = reason
            self._writer.close()
            await self._disconnected.wait()

    async def aclose(self) -> None:
        if self._server is not None:
            self._server.close()
            await self._server.wait_closed()
        await self.disconnect(CloseReason.SUSPEND)
        clients = tuple(self._clients)
        for task in clients:
            task.cancel()
        await asyncio.gather(*clients, return_exceptions=True)

    async def _serve(self, reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        reason = CloseReason.ERROR
        accepted = False
        tasks: tuple[asyncio.Task, ...] = ()
        try:
            async with asyncio.timeout(3):
                kind, length = HEADER.unpack(await reader.readexactly(HEADER.size))
                if kind != UUID or length != 16 or await reader.readexactly(16) != self.uuid.bytes:
                    return
            if self._writer is not None:
                return
            writer.get_extra_info("socket").setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
            accepted = True
            self._writer = writer
            self._close_reason = None
            self._disconnected.clear()
            self._ready.set()
            tasks = (asyncio.create_task(self._read(reader)), asyncio.create_task(self._pace(writer)))
            done, _ = await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
            for task in done:
                task.result()
            reason = CloseReason.CALLER_EOF
        except asyncio.IncompleteReadError as exc:
            if accepted and self._close_reason is None:
                logger.warning("【AudioSocket】媒体帧不完整: %s", exc)
        except (OSError, TimeoutError) as exc:
            if accepted and self._close_reason is None:
                logger.warning("【AudioSocket】媒体连接异常: %s", exc)
        finally:
            if accepted:
                self._claimed = False
                self._ready.clear()
                self.input.deactivate()
                self.output.clear_buffer()
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
            writer.close()
            try:
                async with asyncio.timeout(1):
                    await writer.wait_closed()
            except (OSError, TimeoutError):
                writer.transport.abort()
            if accepted:
                self._writer = None
                self._disconnected.set()
                self._on_disconnect(self._close_reason or reason)

    async def _read(self, reader: asyncio.StreamReader) -> None:
        while True:
            try:
                header = await reader.readexactly(HEADER.size)
            except asyncio.IncompleteReadError as exc:
                if not exc.partial:
                    return
                raise
            kind, length = HEADER.unpack(header)
            payload = await reader.readexactly(length)
            if kind == TERMINATE:
                return
            if kind == ERROR:
                raise ConnectionError("Asterisk reported an AudioSocket error")
            if kind == DTMF:
                logger.debug("【AudioSocket】收到 DTMF 帧")
                if payload:
                    self.on_dtmf(payload[:1].decode("ascii", errors="ignore"))
            if kind == AUDIO and payload:
                if length % 2:
                    logger.warning("【AudioSocket】丢弃未对齐的 PCM: %d bytes", length)
                else:
                    self.input.feed(payload)

    async def _pace(self, writer: asyncio.StreamWriter) -> None:
        loop = asyncio.get_running_loop()
        while True:
            tick = loop.time()
            self.output.send_tick(writer, self._claimed, self.render)
            async with asyncio.timeout(1):
                await writer.drain()
            await asyncio.sleep(max(0, tick + FRAME_SECONDS - loop.time()))
