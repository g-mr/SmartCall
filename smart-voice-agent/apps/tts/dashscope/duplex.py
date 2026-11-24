"""Shared DashScope duplex WebSocket transport for PCM speech synthesis."""

from __future__ import annotations

import asyncio
import contextlib
import json
import logging
import ssl
import uuid
from urllib.parse import urlsplit

import certifi
import websockets

from livekit.agents import (
    DEFAULT_API_CONNECT_OPTIONS,
    APIConnectionError,
    APIConnectOptions,
    APIError,
    tts,
)
from livekit.agents.utils import ConnectionPool

from ...audio_rates import TTS_FRAME_MS
from ..prepared import PreparableTTS

logger = logging.getLogger("voice-agent.tts")

_SSL_CTX = ssl.create_default_context(cafile=certifi.where())

# Cap the run-task/task-started handshake well below the (retry-oriented)
# connection timeout (~10s). A pooled socket that went stale while idle between
# turns still reports OPEN, so ``run-task`` is buffered without error and the
# turn would otherwise block on ``task-started`` for the full connection
# timeout before the framework retries — the intermittent multi-second silence
# between the LLM reply and the first audio. A short bound lets us detect the
# dead socket quickly and swap to a fresh one inline. The handshake normally
# completes in well under a second, so this leaves generous margin.
_HANDSHAKE_TIMEOUT = 4.0

# Bound for the verifiable prewarm probe below. Matches ConnectionPool's own
# connect_timeout default so a dead gateway fails the session well inside Java's
# 30s prepared window instead of being reported as ready.
_PREWARM_TIMEOUT = 10.0


def duplex_parameters(params: dict) -> dict:
    parameters = dict(params)
    if "speech_rate" in parameters:
        parameters.setdefault("rate", parameters.pop("speech_rate"))
    if isinstance(parameters.get("language_hints"), str):
        parameters["language_hints"] = [parameters["language_hints"]]
    return parameters


class DashScopeDuplexTTS(PreparableTTS):
    """Pool connections and stream one DashScope task per synthesis turn."""

    _display_name = "DashScope TTS"

    def __init__(
        self,
        *,
        model: str,
        ws_url: str,
        api_key: str | None,
        voice: str,
        sample_rate: int,
        extra_parameters: dict | None = None,
    ) -> None:
        super().__init__(
            capabilities=tts.TTSCapabilities(streaming=True),
            sample_rate=sample_rate,
            num_channels=1,
        )
        self._voice = voice
        self._model = model
        self._ws_url = ws_url
        self._api_key = api_key
        self._extra_parameters = dict(extra_parameters or {})
        # Reuse websockets across turns: the duplex protocol runs one task per
        # run-task/task-finished cycle, so a cleanly finished connection can
        # host the next turn's task without a new TLS handshake.
        self._pool = ConnectionPool[websockets.ClientConnection](
            connect_cb=self._connect_ws,
            close_cb=self._close_ws,
        )
        # Background tasks closing connections abandoned by barge-in (see
        # _discard_ws); tracked so aclose() can drain them.
        self._closing: dict[websockets.ClientConnection, asyncio.Task[None]] = {}

    async def _connect_ws(self, timeout: float) -> websockets.ClientConnection:
        return await websockets.connect(
            self._ws_url,
            additional_headers={"Authorization": f"Bearer {self._api_key}"} if self._api_key else None,
            max_size=None,
            ssl=_SSL_CTX if urlsplit(self._ws_url).scheme == "wss" else None,
            open_timeout=timeout,
            # Keep pooled sockets warm between turns: regular pings stop
            # gateways/middleboxes from silently dropping an idle connection,
            # and a genuinely dead one is closed (state -> CLOSED) quickly
            # instead of lingering as a stale-but-OPEN socket that would stall
            # the next turn on the run-task handshake.
            ping_interval=10,
            ping_timeout=10,
            # Bound the close handshake so tearing down an abandoned (barge-in)
            # task can't block for the websockets default (~10s) waiting on a
            # busy gateway to acknowledge the close.
            close_timeout=3,
        )

    async def _close_ws(self, ws: websockets.ClientConnection) -> None:
        # ConnectionPool drains discarded connections under its acquisition lock.
        # A close already running in the background can finish independently.
        if ws not in self._closing:
            await ws.close()

    def _discard_ws(self, ws: websockets.ClientConnection) -> None:
        """Tear a connection down immediately (in the background) so the
        provider frees its concurrency slot right away.

        Barge-in abandons the in-flight synthesis task mid-stream. The pool
        only closes removed connections lazily on the next ``get()``, so such
        sockets otherwise linger as *active* tasks server-side; with a small
        concurrent-task limit rapid interruptions pile them
        up and the next run-task is rejected. Closing now releases the slot.
        """
        self._pool.remove(ws)
        if ws not in self._closing:
            task = asyncio.create_task(self._close_ws_quietly(ws))
            self._closing[ws] = task
            task.add_done_callback(lambda _: self._closing.pop(ws, None))
        self._pool.prewarm()

    async def _close_ws_quietly(self, ws: websockets.ClientConnection) -> None:
        try:
            await ws.close()
        except Exception as e:  # best-effort; the turn is already over
            logger.debug("error closing interrupted TTS websocket: %s", e)

    def prewarm(self) -> None:
        """LiveKit 同步钩子；工厂通过 wait_ready 验证可用连接。"""
        self._pool.prewarm()

    async def wait_ready(self) -> None:
        """Open *and verify* the first pooled websocket (§6.5 L432).

        ``ConnectionPool.prewarm()`` only schedules a background task and swallows
        its errors, so calling it proves nothing about readiness — a rejected API key
        would still look "warmed". Borrowing through the public ``get()`` instead
        either returns a live socket or surfaces the real handshake/auth failure,
        and ``put()`` hands it straight back so it stays warm for the first turn.
        The error is deliberately not caught: an unverifiable prewarm must not be
        reported as ready, so ``build_pipeline`` fails before ``session.prepared``
        and Java never dials the SIP leg (§3.1 L127).
        """
        ws = await self._pool.get(timeout=_PREWARM_TIMEOUT)
        self._pool.put(ws)

    async def aclose(self) -> None:
        await self._pool.aclose()
        if self._closing:
            await asyncio.gather(*self._closing.values(), return_exceptions=True)
        await super().aclose()

    @property
    def model(self) -> str:
        return self._model

    def _task_error(self, header: dict, parameters: dict, *, phase: str) -> APIError:
        return APIError(
            f"{self._display_name} failed{phase}: {header.get('error_message')} "
            f"(code={header.get('error_code')})"
        )

    def stream(
        self,
        *,
        conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
    ) -> "DashScopeDuplexStream":
        return DashScopeDuplexStream(tts=self, conn_options=conn_options)

    def prepare_stream(self, *, conn_options: APIConnectOptions) -> DashScopeDuplexStream:
        # _run starts the duplex task before the sender reads its first text.
        return self.stream(conn_options=conn_options)

    def synthesize(
        self,
        text: str,
        *,
        conn_options: APIConnectOptions = DEFAULT_API_CONNECT_OPTIONS,
    ) -> tts.ChunkedStream:
        # The provider only supports streaming synthesis; wrap it so callers that
        # want a one-shot ChunkedStream (e.g. some ``say`` paths) still work.
        return self._synthesize_with_stream(text, conn_options=conn_options)


class DashScopeDuplexStream(tts.SynthesizeStream):
    """Streams LLM tokens into a single DashScope duplex synthesis task."""

    def __init__(
        self,
        *,
        tts: DashScopeDuplexTTS,
        conn_options: APIConnectOptions,
    ) -> None:
        super().__init__(tts=tts, conn_options=conn_options)
        self._tts: DashScopeDuplexTTS = tts

    async def _run(self, output_emitter: tts.AudioEmitter) -> None:
        request_id = uuid.uuid4().hex

        output_emitter.initialize(
            request_id=request_id,
            sample_rate=self._tts.sample_rate,
            num_channels=self._tts.num_channels,
            mime_type="audio/pcm",
            stream=True,
            frame_size_ms=TTS_FRAME_MS,
        )

        pool = self._tts._pool
        try:
            ws = await pool.get(timeout=self._conn_options.timeout)
            self._connection_reused = pool.last_connection_reused
        except (
            websockets.exceptions.WebSocketException,
            OSError,
            asyncio.TimeoutError,
        ) as e:
            raise APIConnectionError(f"{self._tts._display_name} connection failed: {e}") from e

        parameters = {
            **self._tts._extra_parameters,
            "text_type": "PlainText",
            "voice": self._tts._voice,
            "format": "pcm",
            "sample_rate": self._tts.sample_rate,
        }

        # Start the synthesis task before streaming audio. A socket reused from
        # the pool may be closed — or silently half-open — after sitting idle
        # between turns, which would otherwise stall this turn on the
        # task-started handshake; if that happens, drop it and retry once on a
        # freshly dialed socket.
        try:
            ws = await self._start_task(pool, ws, request_id, parameters)
        except APIError as e:
            # run-task was rejected outright (e.g. the provider's concurrent
            # task limit of 3). _start_task has already discarded its socket.
            logger.error("%s run-task rejected: %s", self._tts._display_name, e)
            raise
        except (
            websockets.exceptions.WebSocketException,
            OSError,
            asyncio.TimeoutError,
        ) as e:
            raise APIConnectionError(f"{self._tts._display_name} connection failed: {e}") from e

        try:
            await self._stream_audio(ws, request_id, output_emitter, parameters)
        except (
            websockets.exceptions.WebSocketException,
            OSError,
            asyncio.TimeoutError,
        ) as e:
            self._tts._discard_ws(ws)
            raise APIConnectionError(f"{self._tts._display_name} connection failed: {e}") from e
        except APIError as e:
            logger.error("%s task failed mid-stream: %s", self._tts._display_name, e)
            self._tts._discard_ws(ws)
            raise
        except BaseException:
            # cancelled (barge-in) or failed mid-task: abandon the in-flight
            # duplex task and close the socket right away so the provider frees
            # its concurrency slot instead of letting abandoned tasks pile up
            # across rapid interruptions (see DashScopeDuplexTTS._discard_ws).
            self._tts._discard_ws(ws)
            raise
        else:
            pool.put(ws)

    async def _start_task(
        self,
        pool: "ConnectionPool[websockets.ClientConnection]",
        ws: websockets.ClientConnection,
        task_id: str,
        parameters: dict,
    ) -> websockets.ClientConnection:
        # run-task -> wait for task-started before streaming any text. Sending
        # on a closed pooled socket raises immediately; a silently half-open one
        # buffers the send and is caught by the short task-started timeout. In
        # either case we drop the dead socket and retry once on a fresh one so
        # the turn recovers in ~seconds instead of the full connection timeout.
        run_task = json.dumps(
            {
                "header": {
                    "action": "run-task",
                    "task_id": task_id,
                    "streaming": "duplex",
                },
                "payload": {
                    "task_group": "audio",
                    "task": "tts",
                    "function": "SpeechSynthesizer",
                    "model": self._tts._model,
                    "parameters": parameters,
                    "input": {},
                },
            }
        )
        for attempt in range(2):
            try:
                await ws.send(run_task)
                await self._wait_for_event(
                    ws, parameters, timeout=_HANDSHAKE_TIMEOUT
                )
                return ws
            except (APIError, asyncio.CancelledError):
                self._tts._discard_ws(ws)
                raise
            except (
                websockets.exceptions.WebSocketException,
                OSError,
                asyncio.TimeoutError,
            ) as e:
                self._tts._discard_ws(ws)
                if attempt == 1:
                    raise
                logger.warning(
                    "%s run-task handshake failed on pooled socket (%s); "
                    "retrying on a fresh connection",
                    self._tts._display_name,
                    e,
                )
                ws = await pool.get(timeout=self._conn_options.timeout)
                self._connection_reused = pool.last_connection_reused
        return ws

    async def _stream_audio(
        self,
        ws: websockets.ClientConnection,
        task_id: str,
        output_emitter: tts.AudioEmitter,
        parameters: dict,
    ) -> None:
        output_emitter.start_segment(segment_id=task_id)

        # Feed LLM tokens as they arrive with incremental continue-task
        # messages, then finish-task once the input channel is exhausted.
        async def _feed_text() -> None:
            async for data in self._input_ch:
                if isinstance(data, self._FlushSentinel):
                    # end_input() flushes once before closing; the whole turn is
                    # a single synthesis task, so segment boundaries are no-ops.
                    continue
                if not data:
                    continue
                self._mark_started()
                await ws.send(
                    json.dumps(
                        {
                            "header": {
                                "action": "continue-task",
                                "task_id": task_id,
                                "streaming": "duplex",
                            },
                            "payload": {"input": {"text": data}},
                        }
                    )
                )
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

        feed_task = asyncio.create_task(_feed_text())
        try:
            # drain audio (binary) until task-finished.
            while True:
                msg = await ws.recv()
                if isinstance(msg, (bytes, bytearray)):
                    if msg:
                        output_emitter.push(bytes(msg))
                    continue
                header = json.loads(msg).get("header", {})
                event = header.get("event")
                if event == "task-finished":
                    break
                if event == "task-failed":
                    raise self._tts._task_error(header, parameters, phase="")
            # propagate any error raised while sending text.
            await feed_task
        finally:
            if not feed_task.done():
                feed_task.cancel()
                with contextlib.suppress(asyncio.CancelledError):
                    await feed_task

    async def _wait_for_event(
        self,
        ws: websockets.ClientConnection,
        parameters: dict,
        *,
        timeout: float,
    ) -> None:
        while True:
            msg = await asyncio.wait_for(ws.recv(), timeout=timeout)
            if isinstance(msg, (bytes, bytearray)):
                continue
            header = json.loads(msg).get("header", {})
            event = header.get("event")
            if event == "task-started":
                return
            if event == "task-failed":
                raise self._tts._task_error(header, parameters, phase=" before task-started")
