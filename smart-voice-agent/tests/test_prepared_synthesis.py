import asyncio
import unittest
from unittest.mock import patch

from livekit.agents import APIConnectOptions, tts

from apps.tts.prepared import PreparableTTS, PreparedSynthesis


class FakeStream:
    def __init__(self):
        self.closed = False

    async def aclose(self):
        self.closed = True


class FakeTTS(PreparableTTS):
    def __init__(self):
        super().__init__(
            capabilities=tts.TTSCapabilities(streaming=True),
            sample_rate=16000,
            num_channels=1,
        )
        self.streams = []

    def synthesize(self, text, **kwargs):
        raise NotImplementedError

    def prepare_stream(self, *, conn_options):
        stream = FakeStream()
        self.streams.append(stream)
        return stream


class FakeSpeech:
    def __init__(self, name):
        self.id = name
        self.interrupted = False
        self._done = False
        self._callbacks = []

    def done(self):
        return self._done

    def add_done_callback(self, callback):
        self._callbacks.append(callback)

    def remove_done_callback(self, callback):
        if callback in self._callbacks:
            self._callbacks.remove(callback)

    def cancel(self):
        self.interrupted = self._done = True
        for callback in tuple(self._callbacks):
            callback(self)


class PreparedSynthesisTest(unittest.IsolatedAsyncioTestCase):
    async def test_slow_text_keeps_preparation_until_candidate_budget(self):
        # Scale the former two-second cutoff down to avoid a slow regression test.
        with patch("apps.tts.prepared._PREPARATION_TTL_SECONDS", 0.01):
            prepared = PreparedSynthesis(ttl_seconds=0.5)
            model, speech = FakeTTS(), FakeSpeech("slow-llm")
            try:
                prepared.prepare(speech, model, APIConnectOptions())
                await asyncio.sleep(0.03)
                self.assertFalse(model.streams[0].closed)
                stream = prepared.take(speech, model)
                self.assertIs(stream, model.streams[0])
                await stream.aclose()
            finally:
                await prepared.aclose()

    async def test_abandoned_preparation_still_expires(self):
        prepared = PreparedSynthesis(ttl_seconds=0.01)
        model, speech = FakeTTS(), FakeSpeech("abandoned")
        try:
            prepared.prepare(speech, model, APIConnectOptions())
            await asyncio.sleep(0.05)
            self.assertTrue(model.streams[0].closed)
            self.assertIsNone(prepared.take(speech, model))
        finally:
            await prepared.aclose()

    async def test_replaced_candidate_reuses_stream_without_resetting_expiry(self):
        prepared = PreparedSynthesis(ttl_seconds=0.04)
        model = FakeTTS()
        first, replacement = FakeSpeech("first"), FakeSpeech("replacement")
        try:
            prepared.prepare(first, model, APIConnectOptions())
            first.cancel()
            prepared.prepare(replacement, model, APIConnectOptions())
            self.assertEqual(len(model.streams), 1)
            self.assertIsNone(prepared.take(first, model))
            await asyncio.sleep(0.07)
            self.assertTrue(model.streams[0].closed)
            self.assertIsNone(prepared.take(replacement, model))
        finally:
            await prepared.aclose()

    async def test_call_cleanup_closes_pending_preparation(self):
        prepared = PreparedSynthesis(ttl_seconds=0.5)
        model, speech = FakeTTS(), FakeSpeech("ending")
        prepared.prepare(speech, model, APIConnectOptions())
        await prepared.aclose()
        self.assertTrue(model.streams[0].closed)
        self.assertIsNone(prepared.take(speech, model))


if __name__ == "__main__":
    unittest.main()
