"""CosyVoice-specific handling for DashScope speech synthesis."""

import logging
import re

from livekit.agents import APIError

from ..duplex import DashScopeDuplexTTS

logger = logging.getLogger("voice-agent.tts")


class CosyVoiceTTS(DashScopeDuplexTTS):
    _display_name = "CosyVoice TTS"

    @property
    def provider(self) -> str:
        return "cosyvoice"

    def _task_error(self, header: dict, parameters: dict, *, phase: str) -> APIError:
        error = super()._task_error(header, parameters, phase=phase)
        if header.get("error_code") != "InvalidParameter":
            return error

        message = str(header.get("error_message", ""))
        rejected_instruction = "instruction" in parameters and re.search(
            r"engine return error code:\s*428\b", message, re.IGNORECASE
        ) is not None
        if rejected_instruction and self._extra_parameters.pop("instruction", None) is not None:
            logger.warning(
                "CosyVoice rejected the style instruction (model=%s, voice=%s); "
                "subsequent synthesis will omit it",
                self.model,
                self._voice,
            )
        # LiveKit replays buffered text only before it has emitted audio. A
        # request that already omitted instruction cannot retry this error.
        return APIError(error.message, retryable=rejected_instruction)
