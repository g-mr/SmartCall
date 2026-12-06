"""Cloud streaming ASR plugin for LiveKit Agents (DashScope duplex protocol).

Talks to the same MaaS websocket gateway as the TTS plugin
(``api-ws/v1/inference``) using the run-task / finish-task ASR recognition
protocol with the ``fun-asr-realtime`` model. Implemented as a native
``RecognizeStream`` (``streaming=True``):

  * one websocket is opened per agent session and kept for its lifetime;
  * mic audio is resampled to the configured model rate and forwarded as binary
    frames as it arrives;
  * ``result-generated`` events stream back partial sentences, emitted as
    ``INTERIM_TRANSCRIPT`` until ``sentence_end`` marks a ``FINAL_TRANSCRIPT``.

No local model, no GPU: recognition runs entirely in the cloud, so worker
startup is instant and the deployment server only needs network access.
"""

from __future__ import annotations

import asyncio
import json
import logging
import ssl
import time
import uuid
import weakref
from urllib.parse import urlsplit

import certifi
import websockets

from livekit import rtc
from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS,
    APIConnectionError,
    APIConnectOptions,
    APIError,
    stt,
)
from livekit.agents.types import NOT_GIVEN, NotGivenOr
from livekit.agents.utils import AudioBuffer

from ... import STTFreeQuotaError
from ....logging_utils import redact_secrets

logger = logging.getLogger("voice-agent.stt")

_SSL_CTX = ssl.create_default_context(cafile=certifi.where())


class FunASRSTT(stt.STT):
    """Cloud realtime recognizer (fun-asr-realtime by default).

    所有参数由工厂按 Java 会话快照显式注入，不读 env／全局默认（§6.5 L430）。
    """

    def __init__(
        self,
        *,
        model: str,
        ws_url: str,
        api_key: str | None,
        sample_rate: int,
        max_sentence_silence: int | None,
        language: str,
    ) -> None:
        super().__init__(
            capabilities=stt.STTCapabilities(
                streaming=True,
                interim_results=True,
                offline_recognize=False,
            )
        )
        self._model = model
        self._ws_url = ws_url
        self._api_key = api_key
        self._sample_rate = sample_rate
        self._max_sentence_silence = max_sentence_silence
        self._language = language
        self._streams = weakref.WeakSet[FunASRStream]()
        # Set once the first recognition stream's WebSocket is connected and
        # the cloud task has started (task-started received). Callers can await
        # this to ensure the ASR is live before playing audio that should be
        # interruptible — without it, VAD pauses playback on user speech but no
        # final transcript arrives in time, so the framework treats it as a
        # false interruption and resumes playback (首句打断不了).
        self._ready = asyncio.Event()

    @property
    def model(self) -> str:
        return self._model

    @property
    def provider(self) -> str:
        return "dashscope"

    async def _recognize_impl(
        self,
        buffer: AudioBuffer,
        *,
        language: NotGivenOr[str] = NOT_GIVEN,
        conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
    ) -> stt.SpeechEvent:
        raise NotImplementedError("FunASRSTT is streaming-only; use stream()")

    def stream(
        self,
        *,
        language: NotGivenOr[str] = NOT_GIVEN,
        conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
    ) -> "FunASRStream":
        s = FunASRStream(stt=self, conn_options=conn_options)
        self._streams.add(s)
        return s

    async def aclose(self) -> None:
        for s in list(self._streams):
            await s.aclose()


class FunASRStream(stt.RecognizeStream):
    """One long-lived duplex recognition task per agent session.

    锁定 livekit-agents 1.8.7：``stt.SpeechStream`` 只是 ``RecognizeStream`` 的
    弃用别名，这里直接用规范名，与 ``AliyunRecognizeStream`` 同一套基类。
    """

    def __init__(self, *, stt: FunASRSTT, conn_options: APIConnectOptions) -> None:
        # sample_rate makes the framework resample mic audio to what the
        # cloud task was configured with (mono s16le).
        super().__init__(stt=stt, conn_options=conn_options, sample_rate=stt._sample_rate)
        self._stt: FunASRSTT = stt
        self._speaking = False
        self._samples_sent = 0

    async def _run(self) -> None:
        task_id = uuid.uuid4().hex
        headers = {"Authorization": f"Bearer {self._stt._api_key}"} if self._stt._api_key else None
        try:
            async with websockets.connect(
                self._stt._ws_url,
                additional_headers=headers,
                max_size=None,
                ssl=_SSL_CTX if urlsplit(self._stt._ws_url).scheme == "wss" else None,
                open_timeout=self._conn_options.timeout,
                # Keep the ASR socket warm during silent periods. Without pings
                # the DashScope gateway closes idle connections after ~60s;
                # the framework retries _run() but there's a gap where user
                # speech goes untranscribed.
                ping_interval=10,
                ping_timeout=10,
            ) as ws:
                await self._recognize(ws, task_id)
        except (
            websockets.exceptions.WebSocketException,
            OSError,
            asyncio.TimeoutError,
        ) as e:
            # APIConnectionError is an APIError: the framework retries _run()
            # with a fresh websocket, so a dropped connection self-heals.
            raise APIConnectionError(f"DashScope ASR connection failed: {e}") from e

    async def _recognize(
        self, ws: "websockets.WebSocketClientProtocol", task_id: str
    ) -> None:
        self._speaking = False
        # 1) run-task -> wait for task-started before sending any audio.
        await ws.send(
            json.dumps(
                {
                    "header": {
                        "action": "run-task",
                        "task_id": task_id,
                        "streaming": "duplex",
                    },
                    "payload": {
                        "task_group": "audio",
                        "task": "asr",
                        "function": "recognition",
                        "model": self._stt._model,
                        "parameters": {
                            "format": "pcm",
                            "sample_rate": self._stt._sample_rate,
                            **({"max_sentence_silence": self._stt._max_sentence_silence}
                               if self._stt._max_sentence_silence is not None else {}),
                        },
                        "input": {},
                    },
                }
            )
        )
        while True:
            msg = await asyncio.wait_for(ws.recv(), timeout=self._conn_options.timeout)
            if isinstance(msg, (bytes, bytearray)):
                continue
            header = json.loads(msg).get("header", {})
            if header.get("event") == "task-started":
                break
            if header.get("event") == "task-failed":
                raise self._task_error(header)

        # Signal that the ASR WebSocket is live and the cloud recognition
        # task is ready to receive audio. The entrypoint awaits this before
        # playing the greeting so the first sentence is truly interruptible.
        logger.info("【ASR】Fun-ASR 已就绪 task=%s max_sentence_silence=%s",
                    task_id, self._stt._max_sentence_silence)
        self._stt._ready.set()
        self._speaking = False

        # 2) forward mic audio as it arrives; finish-task once input ends.
        offset_ms = self._samples_sent * 1000 / self._stt._sample_rate
        async def _send_audio() -> None:
            async for data in self._input_ch:
                if isinstance(data, rtc.AudioFrame):
                    await ws.send(data.data.tobytes())
                    self._samples_sent += data.samples_per_channel
                # flush sentinels are no-ops: the cloud task segments speech
                # itself and the session keeps one task for its whole life.
            await ws.send(
                json.dumps(
                    {
                        "header": {
                            "action": "finish-task",
                            "task_id": task_id,
                            "streaming": "duplex",
                        },
                        "payload": {"input": {}},
                    }
                )
            )

        send_task = asyncio.create_task(_send_audio())
        try:
            # 3) stream transcription events until the task ends.
            while True:
                msg = await ws.recv()
                if isinstance(msg, (bytes, bytearray)):
                    continue
                data = json.loads(msg)
                header = data.get("header", {})
                event = header.get("event")
                if event == "result-generated":
                    self._on_result(task_id, data.get("payload", {}), offset_ms)
                elif event == "task-finished":
                    break
                elif event == "task-failed":
                    raise self._task_error(header)
            await send_task
        finally:
            # A task-failed event can arrive as the server closes the socket.
            # Keep that error even if a concurrent audio write also failed.
            send_task.cancel()
            await asyncio.gather(send_task, return_exceptions=True)

    def _task_error(self, header: dict) -> APIError:
        code = header.get("error_code")
        message = redact_secrets(
            f"DashScope ASR ({self._stt.model}) failed: {header.get('error_message')} (code={code})"
        )
        if code == "AllocationQuota.FreeTierOnly":
            return STTFreeQuotaError(message)
        return APIError(message)

    def _on_result(self, task_id: str, payload: dict, offset_ms: float = 0) -> None:
        sentence = payload.get("output", {}).get("sentence") or {}
        if sentence.get("heartbeat"):
            return
        text = (sentence.get("text") or "").strip()
        sentence_id = sentence.get("sentence_id")
        final = sentence.get("sentence_end")
        timing = {"audio_start_ms": sentence.get("begin_time"), "audio_end_ms": sentence.get("end_time"),
                  "task_id": task_id, "sentence_id": sentence_id, "stream_offset_ms": offset_ms}
        if sentence.get("sentence_begin") or (text and not self._speaking):
            self._speaking = True
            self._event_ch.send_nowait(stt.SpeechEvent(
                type=stt.SpeechEventType.START_OF_SPEECH,
                request_id=task_id, speech_start_time=time.time(),
                alternatives=[stt.SpeechData(language=self._stt._language, text="", metadata=timing)],
            ))
        event_type = (
            stt.SpeechEventType.FINAL_TRANSCRIPT
            if final
            else stt.SpeechEventType.INTERIM_TRANSCRIPT
        )
        if text:
            data = stt.SpeechData(
                language=self._stt._language, text=text,
                metadata=timing,
            )
            self._event_ch.send_nowait(
                stt.SpeechEvent(
                    type=event_type,
                    request_id=task_id,
                    alternatives=[data],
                )
            )
        if final and self._speaking:
            self._speaking = False
            self._event_ch.send_nowait(stt.SpeechEvent(
                type=stt.SpeechEventType.END_OF_SPEECH,
                request_id=task_id, speech_end_time=time.time(),
            ))
