import unittest
import time
from types import SimpleNamespace
from unittest.mock import Mock, patch

from livekit.agents import stt

from apps.agent import SmartCallAgent


class PlaybackTranscriptTest(unittest.IsolatedAsyncioTestCase):
    def test_vad_onset_is_bound_while_response_is_still_generating(self):
        handle = SimpleNamespace(id="pending", interrupted=False, done=lambda: False)
        agent = SimpleNamespace(session=SimpleNamespace(current_speech=handle))
        event = SimpleNamespace(new_state="speaking", old_state="listening", created_at=time.time())
        SmartCallAgent._on_user_state_changed(agent, event)
        self.assertIs(agent._interruption_speech, handle)

    def test_finished_response_does_not_claim_a_new_vad_onset(self):
        handle = SimpleNamespace(id="finished", interrupted=False, done=lambda: True)
        agent = SimpleNamespace(session=SimpleNamespace(current_speech=handle))
        event = SimpleNamespace(new_state="speaking", old_state="listening", created_at=time.time())
        SmartCallAgent._on_user_state_changed(agent, event)
        self.assertIsNone(agent._interruption_speech)

    async def transcript(self, *, playing, vad_onset, aec=True):
        event = stt.SpeechEvent(
            type=stt.SpeechEventType.FINAL_TRANSCRIPT,
            alternatives=[stt.SpeechData(language="zh", text="对。")],
        )
        async def source():
            yield event
        agent = SimpleNamespace(
            _cfg=SimpleNamespace(runtime=SimpleNamespace(preemptive=SimpleNamespace(enabled=False))),
            _aec=object() if aec else None,
            _interruption_speech=vad_onset,
            _playing_speech=lambda: playing,
            _user_tap=lambda audio: audio,
            _backchannels=set(),
            _maybe_confirm_interruption=Mock(),
        )
        with patch("apps.agent.Agent.default.stt_node", return_value=source()):
            results = [item async for item in SmartCallAgent.stt_node(agent, None, None)]
        return event, results, agent._maybe_confirm_interruption

    async def test_final_without_vad_cannot_reach_sdk_during_playback(self):
        event, results, confirm = await self.transcript(playing=object(), vad_onset=None)
        self.assertEqual(results, [])
        confirm.assert_not_called()

    async def test_real_barge_in_reaches_sdk(self):
        handle = object()
        event, results, confirm = await self.transcript(playing=handle, vad_onset=handle)
        self.assertEqual(results, [event])
        confirm.assert_called_once_with(handle, "对。", final=True)

    async def test_idle_transcript_does_not_need_barge_in_vad(self):
        event, results, _ = await self.transcript(playing=None, vad_onset=None)
        self.assertEqual(results, [event])

    async def test_without_aec_sdk_final_transcript_fallback_is_preserved(self):
        event, results, _ = await self.transcript(playing=object(), vad_onset=None, aec=False)
        self.assertEqual(results, [event])
