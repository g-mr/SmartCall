"""Native LiveKit streaming STT for DashScope's Qwen realtime protocol.

The endpoint is a query-free base URL. The adapter attaches the model, confirms
session.update, sends Base64 PCM, and translates provider events to SpeechEvent.
Only server_vad mode is exposed: flush markers must not commit its audio buffer.
"""

from __future__ import annotations

import asyncio
import base64
import json
import ssl
import uuid
import weakref
from urllib.parse import urlencode

import certifi
import websockets
from websockets.protocol import State
from livekit import rtc
from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS, APIConnectionError, APIConnectOptions, APIError, stt,
)
from livekit.agents.types import NOT_GIVEN, NotGivenOr

_SSL_CTX = ssl.create_default_context(cafile=certifi.where())


def _event(kind: str, **fields) -> str:
    return json.dumps({"event_id": uuid.uuid4().hex, "type": kind, **fields})


async def _receive(ws) -> dict:
    raw = await ws.recv()
    try:
        data = json.loads(raw)
        if not isinstance(data, dict):
            raise ValueError
    except (ValueError, TypeError, UnicodeDecodeError):
        raise APIError("Qwen ASR returned an invalid event", retryable=False) from None
    if data.get("type") in ("error", "conversation.item.input_audio_transcription.failed"):
        # Provider error messages can echo credentials. Do not expose their body.
        raise APIError("Qwen ASR rejected the request", retryable=False)
    return data


class QwenASRSTT(stt.STT):
    def __init__(self, *, model: str, ws_url: str, api_key: str, sample_rate: int,
                 language: str | None, turn_detection: dict) -> None:
        super().__init__(capabilities=stt.STTCapabilities(
            streaming=True, interim_results=True, offline_recognize=False,
        ))
        self._model, self._ws_url, self._api_key = model, ws_url, api_key
        self._sample_rate, self._language = sample_rate, language
        self._turn_detection = dict(turn_detection)
        self._streams = weakref.WeakSet()
        self._connection_lock = asyncio.Lock()
        self._prewarmed_ws = None
        self._closed = False

    @property
    def model(self) -> str:
        return self._model

    @property
    def provider(self) -> str:
        return "dashscope"

    async def _recognize_impl(self, buffer, *, language=NOT_GIVEN,
                              conn_options=DEFAULT_API_CONNECT_OPTIONS):
        raise NotImplementedError("QwenASRSTT is streaming-only; use stream()")

    def stream(self, *, language: NotGivenOr[str] = NOT_GIVEN,
               conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS):
        if self._closed:
            raise RuntimeError("QwenASRSTT is closed")
        stream = QwenASRStream(stt=self, conn_options=conn_options)
        self._streams.add(stream)
        return stream

    async def _connect(self, options: APIConnectOptions):
        ws = None
        try:
            async with asyncio.timeout(options.timeout):
                ws = await websockets.connect(
                    self._ws_url + "?" + urlencode({"model": self._model}),
                    additional_headers={"Authorization": f"Bearer {self._api_key}"},
                    ssl=_SSL_CTX if self._ws_url.startswith("wss:") else None,
                    open_timeout=options.timeout, close_timeout=1,
                    ping_interval=10, ping_timeout=10, max_size=4 * 1024 * 1024,
                )
                created = await _receive(ws)
                while created.get("type") != "session.created":
                    created = await _receive(ws)
                await ws.send(_event("session.update", session={
                    "modalities": ["text"],
                    "input_audio_format": "pcm",
                    "sample_rate": self._sample_rate,
                    "input_audio_transcription": {"language": self._language} if self._language is not None else {},
                    "turn_detection": dict(self._turn_detection),
                }))
                while (await _receive(ws)).get("type") != "session.updated":
                    pass
                return ws, (created.get("session") or {}).get("id") or str(ws.id)
        except BaseException as exc:
            if ws is not None:
                await ws.close()
            if isinstance(exc, (websockets.exceptions.WebSocketException, OSError, TimeoutError)):
                raise APIConnectionError("Qwen ASR connection or setup failed") from None
            raise

    async def wait_ready(self) -> None:
        """Prewarm an authenticated, configured connection owned by this call."""
        async with self._connection_lock:
            if self._closed:
                raise RuntimeError("QwenASRSTT is closed")
            if self._prewarmed_ws is None or self._prewarmed_ws[0].state != State.OPEN:
                self._prewarmed_ws = await self._connect(DEFAULT_API_CONNECT_OPTIONS)

    async def _acquire_connection(self, options):
        async with self._connection_lock:
            if self._closed:
                raise RuntimeError("QwenASRSTT is closed")
            connection, self._prewarmed_ws = self._prewarmed_ws, None
            if connection is not None and connection[0].state == State.OPEN:
                return connection
            if connection is not None:
                await connection[0].close()
            return await self._connect(options)

    async def aclose(self) -> None:
        self._closed = True
        for stream in list(self._streams):
            await stream.aclose()
        async with self._connection_lock:
            if self._prewarmed_ws is not None:
                await self._prewarmed_ws[0].close()
                self._prewarmed_ws = None


class QwenASRStream(stt.RecognizeStream):
    def __init__(self, *, stt: QwenASRSTT, conn_options: APIConnectOptions):
        super().__init__(stt=stt, conn_options=conn_options, sample_rate=stt._sample_rate)
        self._stt: QwenASRSTT = stt
        self._samples_sent = 0

    async def _run(self) -> None:
        ws = None
        try:
            ws, session_id = await self._stt._acquire_connection(self._conn_options)
            await self._recognize(ws, session_id)
        except (websockets.exceptions.WebSocketException, OSError, TimeoutError):
            raise APIConnectionError("Qwen ASR stream connection failed") from None
        finally:
            if ws is not None:
                await ws.close()

    async def _recognize(self, ws, session_id: str) -> None:
        finishing = False
        finalized = set()
        timing = {}
        offset_ms = self._samples_sent * 1000 / self._stt._sample_rate

        async def send_audio():
            nonlocal finishing
            async for frame in self._input_ch:
                if isinstance(frame, rtc.AudioFrame):
                    await ws.send(_event("input_audio_buffer.append",
                                         audio=base64.b64encode(frame.data).decode("ascii")))
                    self._samples_sent += frame.samples_per_channel
                # Server VAD commits utterances itself; ignore SDK flush markers.
            finishing = True
            await ws.send(_event("session.finish"))

        async def receive_events():
            while True:
                data = await _receive(ws)
                kind = data.get("type")
                item_id = data.get("item_id", "")
                if kind == "session.finished":
                    if not finishing:
                        raise APIConnectionError("Qwen ASR session ended before input finished")
                    return
                event_type, text = None, ""
                if kind == "input_audio_buffer.speech_started":
                    event_type = stt.SpeechEventType.START_OF_SPEECH
                    timing[item_id] = (data.get("audio_start_ms"), None)
                elif kind == "input_audio_buffer.speech_stopped":
                    event_type = stt.SpeechEventType.END_OF_SPEECH
                    if item_id not in finalized:
                        timing[item_id] = (timing.get(item_id, (None, None))[0], data.get("audio_end_ms"))
                elif kind == "conversation.item.input_audio_transcription.text":
                    if item_id and item_id in finalized:
                        continue
                    event_type = stt.SpeechEventType.INTERIM_TRANSCRIPT
                    text = (data.get("text", "") + data.get("stash", "")).strip()
                    if not text:
                        continue
                elif kind == "conversation.item.input_audio_transcription.completed":
                    if item_id and item_id in finalized:
                        continue
                    if item_id:
                        finalized.add(item_id)
                    event_type = stt.SpeechEventType.FINAL_TRANSCRIPT
                    text = (data.get("transcript") or "").strip()
                    if not text:
                        timing.pop(item_id, None)
                        continue
                if event_type is not None:
                    if event_type == stt.SpeechEventType.FINAL_TRANSCRIPT:
                        span = timing.pop(item_id, (None, None))
                    else:
                        span = timing.get(item_id, (None, None))
                    self._event_ch.send_nowait(stt.SpeechEvent(
                        type=event_type, request_id=item_id,
                        alternatives=[stt.SpeechData(
                            language=data.get("language") or self._stt._language or "zh", text=text,
                            metadata={"audio_start_ms": span[0], "audio_end_ms": span[1],
                                      "task_id": session_id, "sentence_id": item_id, "stream_offset_ms": offset_ms},
                        )] if text or event_type == stt.SpeechEventType.START_OF_SPEECH else [],
                    ))

        tasks = [asyncio.create_task(send_audio()), asyncio.create_task(receive_events())]
        try:
            done, _ = await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
            for task in done:
                task.result()
            # The sender may finish before the final transcription arrives.
            # Drain until session.finished, with a bounded shutdown wait.
            await asyncio.wait_for(asyncio.gather(*tasks), self._conn_options.timeout)
        finally:
            for task in tasks:
                if not task.done():
                    task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
