"""推理后端 SPI。

适配层与具体推理框架解耦：``openai_http`` 对接 vLLM-Omni / SGLang 等
OpenAI 兼容端点（``/v1/chat/completions`` + ``modalities=["text","audio"]``），
``mock`` 用于无 GPU 环境验证协议时序。新增后端只需实现 :class:`OmniBackend`。
"""

from .base import OmniBackend, TurnChunk, TurnRequest, create_backend

__all__ = ["OmniBackend", "TurnChunk", "TurnRequest", "create_backend"]
