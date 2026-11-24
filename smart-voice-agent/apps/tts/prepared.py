"""Per-call ownership of a TTS stream that can prepare before text arrives."""

import asyncio
from abc import abstractmethod
from collections.abc import AsyncGenerator, AsyncIterable
from dataclasses import dataclass

from livekit import rtc
from livekit.agents import APIConnectOptions, tts
from livekit.agents.utils import aio
from livekit.agents.voice.speech_handle import SpeechHandle

from ..logging_utils import logger

_PREPARATION_TTL_SECONDS = 2.0


class PreparableTTS(tts.TTS):
    @abstractmethod
    def prepare_stream(self, *, conn_options: APIConnectOptions) -> tts.SynthesizeStream:
        """Open a stream whose transport can start before the first text."""


@dataclass
class _Preparation:
    owner: SpeechHandle | None
    model: PreparableTTS
    stream: tts.SynthesizeStream
    expiry: asyncio.TimerHandle


class PreparedSynthesis:
    def __init__(self, *, ttl_seconds: float = _PREPARATION_TTL_SECONDS) -> None:
        if ttl_seconds <= 0:
            raise ValueError("TTS preparation lifetime must be positive")
        self._ttl_seconds = ttl_seconds
        self._pending: _Preparation | None = None
        self._closing: set[asyncio.Task[None]] = set()

    def prepare(self, handle: SpeechHandle, model: tts.TTS | None, options: APIConnectOptions) -> None:
        if handle.done() or handle.interrupted or not isinstance(model, PreparableTTS):
            return
        pending = self._pending
        if pending is not None:
            owner = pending.owner
            if owner is not None and not owner.done() and not owner.interrupted:
                return
            if pending.model is model:
                if owner is not None:
                    owner.remove_done_callback(self._release_owner)
                pending.owner = handle
                handle.add_done_callback(self._release_owner)
                logger.info("【TTS】复用候选未投喂文本的预建会话 speech_id=%s", handle.id)
                return
            self.discard_pending()
        if self._closing:
            return
        try:
            stream = model.prepare_stream(conn_options=options)
        except Exception as error:
            logger.warning("【TTS】预建会话失败，使用常规合成 error=%s", type(error).__name__)
            return
        expiry = asyncio.get_running_loop().call_later(self._ttl_seconds, self.discard_pending)
        self._pending = _Preparation(handle, model, stream, expiry)
        handle.add_done_callback(self._release_owner)

    def take(self, handle: SpeechHandle | None, model: tts.TTS | None) -> tts.SynthesizeStream | None:
        pending = self._pending
        if pending is None or handle is None or handle is not pending.owner:
            return None
        if model is not pending.model or handle.interrupted or handle.done():
            self.discard_pending()
            return None
        return self._detach()

    def _release_owner(self, handle: SpeechHandle) -> None:
        # A canceled candidate may be replaced while the unused stream is still warm.
        # The original expiry still bounds its lifetime.
        pending = self._pending
        if pending is not None and handle is pending.owner:
            pending.owner = None

    def _detach(self) -> tts.SynthesizeStream | None:
        pending, self._pending = self._pending, None
        if pending is None:
            return None
        pending.expiry.cancel()
        if pending.owner is not None:
            pending.owner.remove_done_callback(self._release_owner)
        return pending.stream

    def discard_pending(self) -> None:
        stream = self._detach()
        if stream is not None:
            task = asyncio.create_task(stream.aclose())
            self._closing.add(task)
            task.add_done_callback(self._on_closed)

    def _on_closed(self, task: asyncio.Task[None]) -> None:
        self._closing.discard(task)
        if not task.cancelled() and (error := task.exception()) is not None:
            logger.warning("【TTS】回收预建会话失败 error=%s", type(error).__name__)

    async def aclose(self) -> None:
        self.discard_pending()
        await asyncio.gather(*self._closing, return_exceptions=True)


async def synthesize_prepared(
    stream: tts.SynthesizeStream, text: AsyncIterable[str],
) -> AsyncGenerator[rtc.AudioFrame, None]:
    async def feed() -> None:
        try:
            async for chunk in text:
                stream.push_text(chunk)
        finally:
            stream.end_input()

    async with stream:
        feeding = asyncio.create_task(feed())
        try:
            async for event in stream:
                yield event.frame
            if feeding.done():
                feeding.result()
        finally:
            await aio.cancel_and_wait(feeding)
            if not feeding.cancelled():
                feeding.exception()
