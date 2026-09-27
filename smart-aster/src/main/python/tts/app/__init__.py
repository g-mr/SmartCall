"""Qwen3-TTS WebSocket 适配层（tts）。

把内网**已部署**的开源 Qwen3-TTS（仅提供 HTTP 接口）包装成**阿里云百炼 Qwen-TTS Realtime
协议的 WebSocket 服务端**，使 ``smart-aster`` 的 ``DashScopeQwenTtsClient`` 零改动接入内网模型。

包结构与 ASR 适配层对称：``config`` / ``audio`` / ``protocol`` / ``backend`` / ``session`` / ``server``。
"""

from __future__ import annotations

__version__ = "1.0.0"
__all__ = ["__version__"]
