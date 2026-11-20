"""Bounded removal of low-energy PCM before the first sound of a reply."""

from array import array

from livekit import rtc

_TRIM_LIMIT_MS = 300
_KEEP_MS = 40
_WINDOW_MS = 10
_QUIET_RMS = 160
_QUIET_PEAK = 300


class LeadingSilence:
    def __init__(self) -> None:
        self._format: tuple[int, int] | None = None
        self._prefix = bytearray()
        self._quiet_samples = 0
        self._finished = False
        self._metadata = {}
        self.trimmed_ms = 0.0
        self.speech_detected = False

    def _frame(self, data: bytes | bytearray) -> rtc.AudioFrame:
        assert self._format is not None
        rate, channels = self._format
        frame = rtc.AudioFrame(bytes(data), rate, channels, len(data) // (channels * 2))
        frame.userdata.update(self._metadata)
        return frame

    def push(self, frame: rtc.AudioFrame) -> list[rtc.AudioFrame]:
        if self._finished:
            if not self.speech_detected:
                self.speech_detected = not _quiet(frame.data.cast("B"))
            return [frame]
        frame_format = frame.sample_rate, frame.num_channels
        if self._format is None:
            self._format = frame_format
            self._metadata = dict(frame.userdata)
        elif self._format != frame_format:
            return [*self.finish(), frame]

        rate, channels = frame_format
        width = channels * 2
        keep = rate * _KEEP_MS // 1000
        scan_limit = rate * (_TRIM_LIMIT_MS + _KEEP_MS) // 1000
        window = max(1, rate * _WINDOW_MS // 1000) * width
        data = frame.data.cast("B")
        for start in range(0, len(data), window):
            available = (scan_limit - self._quiet_samples) * width
            end = min(start + window, len(data), start + available)
            if not _quiet(data[start:end]):
                self.speech_detected = True
                return [*self.finish(), frame] if start == 0 else self._release(data[start:])
            self._quiet_samples += (end - start) // width
            self._prefix.extend(data[start:end])
            del self._prefix[:max(0, len(self._prefix) - keep * width)]
            self.trimmed_ms = (self._quiet_samples - len(self._prefix) // width) * 1000 / rate
            if self._quiet_samples == scan_limit:
                self.speech_detected = not _quiet(data[end:])
                return self._release(data[end:])
        return []

    def _release(self, rest: memoryview) -> list[rtc.AudioFrame]:
        self._prefix.extend(rest)
        return self.finish()

    def finish(self) -> list[rtc.AudioFrame]:
        self._finished = True
        if not self._prefix:
            return []
        frame = self._frame(self._prefix)
        self._prefix.clear()
        return [frame]


def _quiet(data: memoryview) -> bool:
    samples = array("h")
    samples.frombytes(data)
    return (max(map(abs, samples), default=0) <= _QUIET_PEAK
            and sum(sample * sample for sample in samples) <= len(samples) * _QUIET_RMS ** 2)
