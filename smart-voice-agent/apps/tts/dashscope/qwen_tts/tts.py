"""Qwen-Audio-TTS adapter for DashScope duplex speech synthesis."""

from ..duplex import DashScopeDuplexTTS


class QwenTTS(DashScopeDuplexTTS):
    _display_name = "Qwen TTS"

    @property
    def provider(self) -> str:
        return "qwen-audio-tts"
