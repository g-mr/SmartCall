"""部署级配置：只读取部署环境变量，不含任何模型凭证或按通业务参数。

约定（§6.5 L424、§10.4 L596）：
  * 本模块仅保留部署级读取：LiveKit 服务器、worker 派发名、管理服务监听、
    NLS／Doubao 网关连接池调优、控制通道单一 Nginx WSS 地址；
  * 模型凭证（AK/token/api_key/appkey）、音频参数（采样率/断句/音色/音量/语速）、
    VAD/端点/打断/AEC、预生成、话术与指令、转写落盘、录音、挂机回调等，一律改由
    Java 会话快照（``session_contract.SessionConfig``）按通下发，Python 不再从 env
    读取，也**不在插件构造器保留 env fallback**；
  * 清空所有模型 env 后本模块仍可导入、worker 仍可启动；向旧模型 env 注入冲突值
    不改变任何模型连接或行为（工厂只认 ``ModelConfig``）。

部署时由 docker compose 的 env_file 注入（.env）；本地开发若装了 python-dotenv
会自动加载本模块项目根目录的 .env，不依赖 IDE 的工作目录；已有环境变量优先。
"""

from __future__ import annotations

import os
from pathlib import Path

try:  # 本地开发便利：有 dotenv 就加载，没有就跳过
    from dotenv import load_dotenv

    # dotenv 默认在调试器下从 cwd 向上查找，PyCharm 的工作目录可能是仓库根目录。
    # 固定为本 Python 项目的 .env，避免漏读或误读其他模块的配置。
    load_dotenv(Path(__file__).resolve().parent.parent / ".env", override=False)
except ImportError:
    pass


def _int(name: str, default: int) -> int:
    """读取整型环境变量，非法值回退默认值。"""
    try:
        return int(os.getenv(name, "") or default)
    except ValueError:
        return default


def _float(name: str, default: float) -> float:
    """读取浮点环境变量，非法值回退默认值。"""
    try:
        return float(os.getenv(name, "") or default)
    except ValueError:
        return default


def _bool(name: str, default: bool) -> bool:
    """读取布尔环境变量：1/true/yes/on（不分大小写）为真；未设置或空回退默认值。"""
    raw = os.getenv(name)
    if raw is None or raw.strip() == "":
        return default
    return raw.strip().lower() in ("1", "true", "yes", "on")


# ----- LiveKit 自建服务器（worker 连接）-----
# worker 从这里读取服务器地址与 API 凭证。
# 这是部署级基础设施密钥，不属于按通模型凭证。
LIVEKIT_URL = os.getenv("LIVEKIT_URL", "ws://127.0.0.1:7880")
LIVEKIT_API_KEY = os.getenv("LIVEKIT_API_KEY", "devkey")
LIVEKIT_API_SECRET = os.getenv("LIVEKIT_API_SECRET", "")

# ----- 预热连接池（部署级网关约束，工厂显式注入插件）-----
# 阿里网关要求连接建立后 10 秒内必须发指令，否则连接作废；预热连接超过该秒数
# 即视为"可能已坏"，由后台轮换任务丢弃重建。size/max_age 随部署网关特性调整，
# 与按通模型参数无关，故保留在部署配置里（§6.5 L432：max_age/size 显式注入）。
NLS_PREWARM_MAX_AGE = _float("NLS_PREWARM_MAX_AGE", 8.0)
NLS_PREWARM_SIZE = _int("NLS_PREWARM_SIZE", 1)
# 豆包未公开具体空闲断开秒数（错误码仅提到 client send timeout），保守 20 秒轮换。
DOUBAO_PREWARM_MAX_AGE = _float("DOUBAO_PREWARM_MAX_AGE", 20.0)
DOUBAO_PREWARM_SIZE = _int("DOUBAO_PREWARM_SIZE", 1)

# ----- worker 命名派发 -----
# agent 注册名：LiveKit 显式派发（Java owner 的 CreateAgentDispatch 指名派单）；
# 缺少有效 Java 绑定的任务由 worker 拒绝（§6.5 L441）。
AGENT_NAME = os.getenv("AGENT_NAME", "smartcall-agent")

# Asterisk 可访问的本实例地址，随 AudioSocket 动态端口上报给 Java。
AUDIOSOCKET_ADVERTISE_HOST = os.getenv("AUDIOSOCKET_ADVERTISE_HOST", "127.0.0.1").strip()
# 每通电话只从本实例的 TCP 端口范围内分配监听端口。
_port_range_setting = os.getenv("AUDIOSOCKET_PORT_RANGE", "40000-40199")
try:
    _port_start, _port_end = map(int, _port_range_setting.split("-"))
    if not 1 <= _port_start <= _port_end <= 65535:
        raise ValueError
except ValueError:
    raise ValueError("AUDIOSOCKET_PORT_RANGE must be START-END with 1 <= START <= END <= 65535") from None
AUDIOSOCKET_PORT_RANGE = range(_port_start, _port_end + 1)

# ----- STT 预飞抢跑（apps/stt/preflight.py）-----
# 开启后用稳定的 ASR 中间结果在最终转写到达前抢先启动 LLM/TTS，正文一致才采纳。
# 关闭时不包事件流，AgentSession 直接拿原生 VAD。代码路径级开关，故留在 env 而不进
# Java 会话快照。
STT_PREFLIGHT_ENABLED = _bool("STT_PREFLIGHT_ENABLED", False)

# ----- 控制通道（apps/java_channel.py）-----
# 单一 Nginx WSS 地址：Python 作为客户端连到这里（不感知 owner 实例），Nginx
# 终止 TLS 后反代到任一 Java holder，holder 经 Pub/Sub 中继回 owner（§6.3 L401）。
# bootstrap／reconnect 令牌由 Java owner 用部署级服务签名密钥签发，经 dispatch
# metadata／hello 下发，Python 只回呈不自签、不本地验签，故此处**不含任何签名密钥**。
# 握手 10s／心跳 20s／重连窗口 30s／最多 3 次是两端必须一致的协议常量，定义在
# java_channel.py，不做成单侧 env（避免只改一端造成时序漂移）。
CONTROL_WS_URL = os.getenv("CONTROL_WS_URL", "")
