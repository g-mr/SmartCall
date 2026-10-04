"""Qwen3-Omni WebSocket 适配层（v3ws）

把内网自部署的 Qwen3-Omni 推理服务（vLLM-Omni / 任意 OpenAI 兼容音频输出端点）
包装成阿里云百炼 Omni Realtime V3 WebSocket 协议服务端，
使 smart-aster 的 ``BailianRealtimeOmniV3Adapter`` / ``BailianRealtimeOmniV3Session``
仅通过修改智能体的 ``url`` 配置即可零改动接入。

模块划分::

    config        配置模型与加载（YAML + 环境变量覆盖）
    protocol      协议事件常量与服务端事件构造器（DashScope Omni V3 契约）
    audio         PCM / Base64 / 重采样 / WAV 工具
    vad           服务端语音活动检测（Silero → WebRTC → 能量 三级回退）
    asr           用户语音转写（复用端对端 Omni 模型，无外部 ASR 依赖）
    backend       推理后端 SPI（openai_http=内网 OpenAI 兼容端点、mock=无 GPU 联调）
    session       会话编排（轮次状态机、流式响应、打断、Function Calling）
    server        Starlette 应用装配（WebSocket 端点、健康检查、并发闸门）
"""

__version__ = "1.0.0"
