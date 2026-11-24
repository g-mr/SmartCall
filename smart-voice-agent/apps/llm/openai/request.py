"""OpenAI 兼容适配器共享的模型参数格式。"""

from copy import deepcopy
from typing import Any


def request_body(params: dict[str, Any]) -> dict[str, Any]:
    """平铺参数优先；兼容旧的 extra_body 包装，不修改会话快照。"""
    flat = deepcopy(params)
    legacy = flat.pop("extra_body", {})
    if not isinstance(legacy, dict):
        raise ValueError("invalid_param:extra_body")
    return {**legacy, **flat}
