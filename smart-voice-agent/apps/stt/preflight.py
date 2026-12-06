"""Use stable partials to prepare replies while ASR finishes the turn."""

import asyncio
import time
from collections.abc import AsyncGenerator, Callable
from dataclasses import replace

from livekit import rtc
from livekit.agents import stt, vad
from livekit.agents.metrics import VADMetrics
from livekit.agents.tokenize.basic import split_words
from livekit.agents.utils import aio

from ..logging_utils import logger

_STABILITY_SECONDS = 0.12
_PAUSE_STABILITY_SECONDS = 0.05
_VAD_PAUSE_SECONDS = 0.096
_MIN_WORDS = 2
_TRAILING_PUNCTUATION = "。！？!?，,、；;：:….\"“”‘’'「」『』（）【】 \t"
# Internal punctuation, digits and case can change meaning. Ignore only sentence endings.
_TERMINATORS = "。！？!? \t"
_COMPLETE_ENDINGS = (
    "吗", "呢", "吧", "啊", "呀", "嘛", "了", "的", "过",
    "什么", "多少", "为什么", "哪里", "哪儿", "谁",
    "能不能", "是不是", "有没有", "要不要", "好不好", "行不行", "可不可以",
    "多少钱", "钱", "贵",
)


class SpeechPause:
    """A short VAD pause used only to start speculative work."""

    def __init__(self) -> None:
        self.active = False
        self.changed = asyncio.Event()

    def observe(self, event: vad.VADEvent) -> None:
        paused = (event.type == vad.VADEventType.END_OF_SPEECH or
                  event.type == vad.VADEventType.INFERENCE_DONE
                  and event.speaking and event.raw_accumulated_silence >= _VAD_PAUSE_SECONDS)
        # Keep the confirmed pause active across idle inference frames until speech resumes.
        if (event.type == vad.VADEventType.INFERENCE_DONE and not event.speaking
                and event.raw_accumulated_speech == 0):
            return
        if paused != self.active:
            self.active = paused
            self.changed.set()


class PauseObservingVAD(vad.VAD):
    """Tap the existing VAD stream before forwarding the same events to LiveKit."""

    def __init__(self, source: vad.VAD, pause: SpeechPause | None,
                 observe: Callable[[vad.VADEvent], None] | None = None) -> None:
        super().__init__(capabilities=source.capabilities)
        self._source = source
        self._pause = pause
        self._observe = observe
        source.on("metrics_collected", self._forward_metrics)

    @property
    def model(self) -> str:
        return self._source.model

    @property
    def provider(self) -> str:
        return self._source.provider

    def _forward_metrics(self, metrics: VADMetrics) -> None:
        self.emit("metrics_collected", metrics)

    def stream(self) -> vad.VADStream:
        return _PauseObservingStream(self._source.stream(), self._pause, self._observe)

    async def aclose(self) -> None:
        self._source.off("metrics_collected", self._forward_metrics)


class _PauseObservingStream(vad.VADStream):
    def __init__(self, source: vad.VADStream, pause: SpeechPause | None,
                 observe: Callable[[vad.VADEvent], None] | None) -> None:
        self._source = source
        self._pause = pause
        self._observe = observe

    async def _main_task(self) -> None:
        # The underlying stream owns the inference task.
        raise NotImplementedError

    def push_frame(self, frame: rtc.AudioFrame) -> None:
        self._source.push_frame(frame)

    def flush(self) -> None:
        self._source.flush()

    def end_input(self) -> None:
        self._source.end_input()

    async def aclose(self) -> None:
        await self._source.aclose()

    async def __anext__(self) -> vad.VADEvent:
        event = await anext(self._source)
        if self._pause is not None:
            self._pause.observe(event)
        if self._observe is not None:
            self._observe(event)
        return event


def preserve_equivalent_candidate(activity, final_text: str) -> None:
    """Keep a matching candidate through the pinned LiveKit 1.8.7 FINAL handler.

    That handler compares the accumulated text literally before the SDK's final
    compatibility check. Update its comparison text only for terminal punctuation
    differences. The original FINAL still goes through ASR handling and Java.
    """
    candidate = getattr(activity, "_preemptive_generation", None)
    recognition = getattr(activity, "_audio_recognition", None)
    predicted = getattr(recognition, "_audio_preflight_transcript", "")
    if not candidate or not predicted or candidate.info.new_transcript != predicted:
        return
    actual = f"{recognition._audio_transcript} {final_text}".lstrip()
    if predicted == actual:
        return
    if predicted.rstrip(_TERMINATORS) == actual.rstrip(_TERMINATORS):
        recognition._audio_preflight_transcript = actual
        logger.info("【预飞】最终文本正文一致，复用候选 chars=%d", len(actual))
    else:
        activity._cancel_preemptive_generation()


async def preflight_transcripts(
    source: AsyncGenerator[stt.SpeechEvent, None], *,
    pause: SpeechPause | None = None, max_candidates: int = 2,
) -> AsyncGenerator[stt.SpeechEvent, None]:
    loop = asyncio.get_running_loop()
    kinds = stt.SpeechEventType
    partial: stt.SpeechEvent | None = None
    partial_key = sent_key = ""
    word_count = sent_count = 0
    changed_at = 0.0
    request_id = ""
    read = asyncio.create_task(anext(source))
    pause_changed = asyncio.create_task(pause.changed.wait()) if pause is not None else None
    try:
        while True:
            near_end = pause is not None and pause.active
            # Hold one slot for the more recent transcript at a speech pause.
            budget = max_candidates if near_end or pause is None else max_candidates - 1
            eligible = (partial is not None and word_count >= _MIN_WORDS and sent_count < budget
                        and partial_key != sent_key
                        and (near_end or partial.alternatives[0].text.rstrip(_TRAILING_PUNCTUATION)
                             .endswith(_COMPLETE_ENDINGS)))
            ready_at = changed_at + (_PAUSE_STABILITY_SECONDS if near_end else _STABILITY_SECONDS)
            waiting = {read, pause_changed} if pause_changed is not None else {read}
            done, _ = await asyncio.wait(
                waiting, timeout=max(0, ready_at - loop.time()) if eligible else None,
                return_when=asyncio.FIRST_COMPLETED,
            )
            if pause_changed is not None and pause_changed in done:
                pause.changed.clear()
                pause_changed = asyncio.create_task(pause.changed.wait())
            if read not in done:
                if not done and eligible and near_end == (pause is not None and pause.active):
                    sent_key, sent_count = partial_key, sent_count + 1
                    logger.info("【预飞】触发 chars=%d words=%d revision=%d vad_pause=%s request_id=%s",
                                len(partial_key), word_count, sent_count, near_end, request_id)
                    yield replace(partial, type=kinds.PREFLIGHT_TRANSCRIPT, created_at=time.time())
                continue

            try:
                event = read.result()
            except StopAsyncIteration:
                return
            new_request = bool(event.request_id and request_id and event.request_id != request_id)
            if new_request or event.type in (kinds.START_OF_SPEECH, kinds.FINAL_TRANSCRIPT):
                partial, partial_key, sent_key = None, "", ""
                word_count, sent_count = 0, 0
            if event.request_id:
                request_id = event.request_id
            if event.type in (kinds.INTERIM_TRANSCRIPT, kinds.PREFLIGHT_TRANSCRIPT):
                text = event.alternatives[0].text if event.alternatives else ""
                key = text.rstrip(_TERMINATORS)
                if event.type == kinds.PREFLIGHT_TRANSCRIPT:
                    if not key or key == sent_key or sent_count >= max_candidates:
                        read = asyncio.create_task(anext(source))
                        continue
                    sent_key, sent_count = key, sent_count + 1
                else:
                    partial = event if key else None
                    if key != partial_key:
                        partial_key = key
                        word_count = len(split_words(text, ignore_punctuation=True, split_character=True))
                        changed_at = loop.time()
            yield event
            read = asyncio.create_task(anext(source))
    finally:
        if pause_changed is not None:
            await aio.cancel_and_wait(pause_changed)
        if not read.done():
            await aio.cancel_and_wait(read)
        elif not read.cancelled():
            read.exception()
        await source.aclose()
