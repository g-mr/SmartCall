"""Thinking defaults for known hybrid Qwen models on the phone pipeline."""

import re
from typing import Any
from urllib.parse import urlsplit


_HYBRID_QWEN = re.compile(r"qwen3\.[5-8]-(?:max|plus|flash)(?:-0902)?(?:-\d{4}-\d{2}-\d{2})?")
_OMNI = re.compile(r"qwen3\.8-omni-flash(?:-\d{4}-\d{2}-\d{2})?")
_QWEN4_MAX = re.compile(r"qwen4-max(?:-\d{4}-\d{2}-\d{2})?", re.IGNORECASE)
_THINKING_PARAMS = {"enable_thinking", "reasoning_effort", "thinking_budget"}


def is_qwen4_max(model: str) -> bool:
    return _QWEN4_MAX.fullmatch(model) is not None


def prepare_qwen_phone_params(model: str, endpoint: str, params: dict[str, Any]) -> None:
    """Use direct replies on Bailian when the binding leaves thinking unspecified."""
    if is_qwen4_max(model):
        if "max_tokens" in params:
            params.setdefault("max_completion_tokens", params.pop("max_tokens"))
        if _THINKING_PARAMS.isdisjoint(params):
            params["reasoning_effort"] = "none"
        # The call history keeps answers and tool calls, without the model's reasoning trace.
        params.setdefault("preserve_thinking", False)
        return
    if not _THINKING_PARAMS.isdisjoint(params):
        return
    host = urlsplit(endpoint).hostname or ""
    if host not in ("dashscope.aliyuncs.com", "dashscope-intl.aliyuncs.com") and not host.endswith(".maas.aliyuncs.com"):
        return
    if _HYBRID_QWEN.fullmatch(model):
        params["enable_thinking"] = False
    elif _OMNI.fullmatch(model):
        params["reasoning_effort"] = "none"
