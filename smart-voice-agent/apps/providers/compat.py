"""Explicit routing for snapshots that predate the adapter field.

Unknown DashScope STT models require an explicit adapter; there is no default
that could send a new protocol to an incompatible recognizer.
"""

import re
from urllib.parse import urlsplit

from ..llm.dashscope.thinking import is_qwen4_max
from ..session_contract import ModelConfig
from ..tts.dashscope import is_cosyvoice_model


_LEGACY_ADAPTERS = {
    ("stt", "aliyun"): "nls",
    ("tts", "aliyun"): "nls",
    ("tts", "doubao"): "seed_tts",
    ("llm", "openai"): "chat_completions",
    ("llm", "dashscope"): "generation",
    ("llm", "deepseek"): "responses",
}


def is_model_version(model: str, *names: str) -> bool:
    """Accept known model IDs and their dated snapshots, not arbitrary substrings."""
    return any(re.fullmatch(re.escape(name) + r"(?:-\d{4}-\d{2}-\d{2})?", model)
               for name in names)


def legacy_adapter(kind: str, config: ModelConfig) -> str | None:
    if (kind, config.provider) == ("llm", "dashscope") and is_qwen4_max(config.model):
        if not urlsplit(config.endpoint).path.rstrip("/").endswith("/generation"):
            return "chat_completions"
    if (kind, config.provider) == ("tts", "dashscope"):
        return None if is_cosyvoice_model(config.model) else "qwen_tts"
    if (kind, config.provider) == ("stt", "dashscope"):
        if is_model_version(config.model, "fun-asr-realtime", "fun-asr-flash-8k-realtime",
                            "paraformer-realtime-v2", "paraformer-realtime-8k-v2"):
            return "fun_asr_realtime"
        if is_model_version(config.model, "qwen3-asr-flash-realtime"):
            return "qwen_asr_realtime"
        return None
    return _LEGACY_ADAPTERS.get((kind, config.provider))
