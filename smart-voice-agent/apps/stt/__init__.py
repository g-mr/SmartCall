# ASR 插件集合：每种供应商一个子包，后续新增 ASR 往这里加。

from livekit.agents import APIError

PHONE_SENTENCE_SILENCE_MS = 250


class STTFreeQuotaError(APIError):
    """The provider requires a quota or billing change before recognition can resume."""

    def __init__(self, message: str) -> None:
        super().__init__(message, retryable=False)
