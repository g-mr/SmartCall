"""Qwen3-ASR WebSocket 适配层（asr）

把内网私有化部署的 **Qwen3-ASR**（https://modelscope.cn/models/Qwen/Qwen3-ASR-1.7B）
包装成 **阿里云百炼 Omni Realtime 语音识别 WebSocket 协议**服务端，使 smart-aster 的
``DashScopeQwenAsrClient``（基于 DashScope SDK ``OmniRealtimeConversation``）仅需把
``ivr.dashscope.websocket-url`` 指向本服务即可零改动接入，行为与直连百炼一致。

设计要点：
    * 开源 Qwen3-ASR 只提供 **HTTP SSE**（vLLM OpenAI 兼容 ``/v1/chat/completions`` 流式），
      不支持 Java SDK 期望的实时 WebSocket；本适配层在两者之间做协议转换。
    * Java 侧以 ``enableTurnDetection=true`` 依赖服务端 VAD 断句，故本层内置服务端 VAD，
      检测到一句话结束后再把整段 PCM 交给 Qwen3-ASR 转写，产出
      ``conversation.item.input_audio_transcription.completed`` 事件。

模块划分::

    config      配置模型与加载（YAML + ASRWS_* 环境变量覆盖）
    audio       PCM / Base64 / 重采样 / WAV 封装工具
    vad         服务端语音活动检测（Silero → WebRTC → 能量 三级回退）
    protocol    百炼 Omni Realtime ASR 协议事件常量与服务端事件构造器
    backend     Qwen3-ASR HTTP SSE 后端 SPI（openai_http=生产、mock=无 GPU 联调）
    session     会话编排（音频缓冲、VAD 断句、转写、事件下发）
    server      Starlette 应用装配（WebSocket 端点、健康检查、并发闸门）
"""

__version__ = "1.0.0"
