import gc
import unittest
from array import array
from unittest.mock import patch

from livekit import rtc

from apps.common.echo_cancel import EchoCanceller


class FakeAPM:
    def __init__(self, **kwargs):
        self.rendered = []

    def set_stream_delay_ms(self, delay):
        pass

    def process_reverse_stream(self, frame):
        self.rendered.append(frame.data.tobytes())

    def process_stream(self, frame):
        pass


def frame(value=0, samples=160):
    return rtc.AudioFrame(array("h", [value] * samples).tobytes(), 16000, 1, samples)


class EchoReferenceClockTest(unittest.TestCase):
    def setUp(self):
        with patch("apps.common.echo_cancel.rtc.AudioProcessingModule", FakeAPM):
            self.aec = EchoCanceller()

    def tearDown(self):
        del self.aec
        gc.collect()

    def test_tts_burst_does_not_advance_render_ahead_of_capture(self):
        self.aec.push_render(frame(1000, samples=160 * 30))
        self.assertEqual(self.aec._apm.rendered, [])
        self.aec.process_capture(frame())
        self.assertEqual(len(self.aec._apm.rendered), 1)
        self.assertEqual(self.aec._apm.rendered[0], frame(1000).data.tobytes())

    def test_silence_keeps_the_reference_clock_running_between_turns(self):
        self.aec.process_capture(frame(samples=320))
        self.assertEqual(self.aec._apm.rendered, [bytes(320), bytes(320)])

    def test_paused_playout_preserves_reference_until_resume(self):
        self.aec.push_render(frame(1000))
        self.aec.pause_render()
        self.aec.process_capture(frame())
        self.aec.resume_render()
        self.aec.process_capture(frame())
        self.assertEqual(self.aec._apm.rendered, [bytes(320), frame(1000).data.tobytes()])

    def test_interruption_drops_unplayed_reference_audio(self):
        self.aec.push_render(frame(1000, samples=320))
        self.aec.clear_render()
        self.aec.process_capture(frame())
        self.assertEqual(self.aec._apm.rendered, [bytes(320)])


if __name__ == "__main__":
    unittest.main()
