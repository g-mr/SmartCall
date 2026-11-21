import unittest
from collections import deque

from livekit.agents.voice.io import AudioInput

from apps.common.echo_cancel import EchoCancelledInput


class FakeInput(AudioInput):
    def __init__(self, frames):
        super().__init__(label="phone")
        self.frames = deque(frames)
        self.attachments = 0
        self.detachments = 0

    async def __anext__(self):
        if not self.frames:
            raise StopAsyncIteration
        return self.frames.popleft()

    def on_attached(self):
        self.attachments += 1

    def on_detached(self):
        self.detachments += 1


class FakeCanceller:
    def __init__(self, outputs):
        self.outputs = iter(outputs)
        self.captured = []

    def process_capture(self, frame):
        self.captured.append(frame)
        return next(self.outputs)


class EchoCancelledInputTest(unittest.IsolatedAsyncioTestCase):
    async def test_raw_echo_is_replaced_once_before_consumers_read_audio(self):
        raw1, raw2, clean1, clean2 = [object() for _ in range(4)]
        source = FakeInput([raw1, raw2])
        canceller = FakeCanceller([[], [clean1, clean2]])
        audio = EchoCancelledInput(source, canceller)
        frames = [frame async for frame in audio]
        self.assertEqual(frames, [clean1, clean2])
        self.assertEqual(canceller.captured, [raw1, raw2])
        self.assertNotIn(raw1, frames)
        self.assertNotIn(raw2, frames)

    async def test_input_enable_and_disable_reach_room_input(self):
        source = FakeInput([])
        audio = EchoCancelledInput(source, FakeCanceller([]))
        audio.on_attached()
        audio.on_detached()
        audio.on_attached()
        self.assertEqual(source.attachments, 2)
        self.assertEqual(source.detachments, 1)


if __name__ == "__main__":
    unittest.main()
