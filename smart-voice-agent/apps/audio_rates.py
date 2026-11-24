"""Phone PCM is always 8k; each speech endpoint has its own wire rate."""

PHONE_SAMPLE_RATE = 8000
TTS_FRAME_MS = 40
MODEL_SAMPLE_RATES = frozenset({8000, 16000, 22050, 24000, 32000, 44100, 48000})


def model_sample_rate(params: dict) -> int:
    """Only an absent field defaults. Never coerce null/string/bool values."""
    rate = params.get("sample_rate", PHONE_SAMPLE_RATE)
    if type(rate) is not int or rate not in MODEL_SAMPLE_RATES:
        raise ValueError("invalid_model_sample_rate")
    return rate
