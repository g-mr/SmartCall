"""One-shot WebSocket TTS lifecycle shared by the NLS and Doubao protocols."""

import asyncio
import time
from abc import abstractmethod
from collections.abc import AsyncIterator
from contextlib import suppress

from livekit.agents import APIConnectionError, APIConnectOptions, tts
from livekit.agents.utils import aio, shortuuid
from websockets.asyncio.client import ClientConnection
from websockets.exceptions import ConnectionClosed

from ..audio_rates import TTS_FRAME_MS
from ..common.ws_prewarm import PrewarmWsPool
from ..logging_utils import logger


class WebSocketSynthesisStream(tts.SynthesizeStream):
    def __init__(self, *, model: tts.TTS, conn_options: APIConnectOptions,
                 pool: PrewarmWsPool, open_early: bool = False) -> None:
        super().__init__(tts=model, conn_options=conn_options)
        self._pool = pool
        self._open_early = open_early

    async def _run(self, output_emitter: tts.AudioEmitter) -> None:
        output_emitter.initialize(
            request_id=shortuuid(), sample_rate=self._tts.sample_rate,
            num_channels=1, mime_type="audio/pcm", stream=True, frame_size_ms=TTS_FRAME_MS,
        )
        session_id = self._new_session_id()
        ws = None
        try:
            prepared = await self._prepare_first_text(session_id)
            if prepared is None:
                return
            first_text, ws = prepared
            output_emitter.start_segment(segment_id=session_id)
            sender = asyncio.create_task(self._send_text(ws, session_id, first_text))
            try:
                await self._recv_audio(ws, output_emitter)
            finally:
                await aio.cancel_and_wait(sender)
                if not sender.cancelled():
                    sender.result()
            output_emitter.end_segment()
        except ConnectionClosed as error:
            raise APIConnectionError("TTS WebSocket 连接断开") from error
        finally:
            if ws is not None:
                await self._close_socket(ws)

    async def _text_chunks(self) -> AsyncIterator[str]:
        async for item in self._input_ch:
            if isinstance(item, str) and item:
                yield item

    async def _prepare_first_text(self, session_id: str) -> tuple[str, ClientConnection] | None:
        opening = None
        if self._open_early:
            self._open_early = False  # SDK 重试使用正常的按需路径
            opening = asyncio.create_task(self._open_session(session_id))
        try:
            first_text = await anext(self._text_chunks(), None)
            if first_text is None:
                return None
            self._mark_started()
            if opening is not None:
                try:
                    ws = await asyncio.shield(opening)
                except (APIConnectionError, ConnectionClosed, OSError, TimeoutError):
                    pass  # 已有文本，按普通路径重新建立会话
                else:
                    opening = None  # 连接交给 _run
                    return first_text, ws
            return first_text, await self._open_session(session_id)
        finally:
            if opening is not None:
                opening.cancel()
                ws, = await asyncio.gather(opening, return_exceptions=True)
                if not isinstance(ws, BaseException):
                    await self._close_socket(ws)

    async def _open_session(self, session_id: str) -> ClientConnection:
        retry = True
        while True:
            try:
                return await self._connect_and_handshake(session_id)
            except (ConnectionClosed, TimeoutError) as error:
                if not retry:
                    raise APIConnectionError("TTS 建立会话失败") from error
                retry = False
                logger.warning("【TTS】会话握手失败，换连接重试 error=%s", type(error).__name__)

    async def _connect_and_handshake(self, session_id: str) -> ClientConnection:
        t0 = time.perf_counter()
        try:
            ws, reused = await self._pool.acquire()
        except (OSError, ConnectionClosed) as error:
            raise APIConnectionError("TTS WebSocket 建连失败") from error
        acquire_time = time.perf_counter() - t0
        self._acquire_time += acquire_time
        self._connection_reused = reused
        logger.info("【TTS】取得连接（预热命中=%s，耗时 %.0fms）",
                    "是" if reused else "否", acquire_time * 1000)
        try:
            started = time.perf_counter()
            await self._handshake(ws, session_id)
        except BaseException:
            await self._close_socket(ws)
            raise
        logger.info("【耗时】TTS 会话握手：%.0fms session=%s",
                    (time.perf_counter() - started) * 1000, session_id)
        return ws

    @staticmethod
    async def _close_socket(ws: ClientConnection) -> None:
        with suppress(Exception):
            await ws.close()

    @abstractmethod
    def _new_session_id(self) -> str: ...

    @abstractmethod
    async def _handshake(self, ws: ClientConnection, session_id: str) -> None: ...

    @abstractmethod
    async def _send_text(self, ws: ClientConnection, session_id: str, first_text: str) -> None: ...

    @abstractmethod
    async def _recv_audio(self, ws: ClientConnection, output_emitter: tts.AudioEmitter) -> None: ...
