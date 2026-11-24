"""Observe pause, buffer clear, and playout on the telephone audio output."""

from collections.abc import Callable

from livekit import rtc
from livekit.agents.voice.io import AudioOutput, AudioOutputCapabilities


class ObservedAudioOutput(AudioOutput):
    def __init__(self, output: AudioOutput, observe: Callable[[str], None]) -> None:
        super().__init__(
            label="SmartCall telephone",
            capabilities=AudioOutputCapabilities(pause=True),
            next_in_chain=output,
            sample_rate=output.sample_rate,
        )
        self._observe = observe
        self._paused = False

    async def capture_frame(self, frame: rtc.AudioFrame) -> None:
        await self.next_in_chain.capture_frame(frame)
        await super().capture_frame(frame)

    def flush(self) -> None:
        super().flush()
        self.next_in_chain.flush()

    def clear_buffer(self) -> None:
        self.next_in_chain.clear_buffer()
        self._observe("clear_requested")

    def pause(self) -> None:
        super().pause()
        if not self._paused:
            self._paused = True
            self._observe("pause")

    def resume(self) -> None:
        super().resume()
        if self._paused:
            self._paused = False
            self._observe("resume")
