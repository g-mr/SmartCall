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


def _csv(name: str) -> list[str]:
    """读取逗号分隔的列表型环境变量：去空白与空项；未设置返回空列表。"""
    return [p.strip() for p in os.getenv(name, "").split(",") if p.strip()]


# ----- LiveKit 自建服务器（worker 连接 + SIP 对象注册 REST）-----
# worker（cli.run_app）与 sip_provision.py 从这里取服务器地址与 API 凭证；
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

# ----- LiveKit SIP 运行期对象声明式注册（apps/sip_provision.py）-----
# .env 是 inbound trunk / outbound trunk / callee dispatch 三类对象的唯一权威声明：
# worker 启动与周期自检时把 LiveKit 里的对象对账成这里的值——缺失即建、受管字段漂移
# 即 update 整体覆盖、一致则不动；按名称匹配，只管理本模块声明的对象，不删其他线路/规则。
# 注册复用上面的 LIVEKIT_API_KEY/SECRET（SDK 自签令牌默认带 sip:admin），零新增凭证。
# 总开关关闭、或关键地址（SIP_TRUNK_ADDRESS 与 SIP_INBOUND_ALLOWED_ADDRESSES）全空时
# 整体跳过：本地无 livekit-sip 也能起 worker，dashscope 路径不依赖 SIP。
SIP_PROVISION_ENABLED = _bool("SIP_PROVISION_ENABLED", True)
# 周期自检间隔（秒）：对象被误删/漂移后自动纠偏，保证来电可落房间；下限 30s 防误配打爆 LiveKit。
SIP_PROVISION_INTERVAL = _float("SIP_PROVISION_INTERVAL", 300.0)

# Asterisk（livekit-sip 对端）地址与 SIP 认证：inbound 放行来源、outbound 出局网关共用。
SIP_TRUNK_ADDRESS = os.getenv("SIP_TRUNK_ADDRESS", "")  # 如 192.168.1.120:5060
SIP_AUTH_USERNAME = os.getenv("SIP_AUTH_USERNAME", "")
SIP_AUTH_PASSWORD = os.getenv("SIP_AUTH_PASSWORD", "")

# inbound trunk（Asterisk → livekit-sip 入局；callee dispatch 绑定它）。
SIP_INBOUND_NAME = os.getenv("SIP_INBOUND_NAME", "asterisk-inbound")
SIP_INBOUND_NUMBERS = _csv("SIP_INBOUND_NUMBERS")  # 受控被叫号码，空=不限
# 放行来源：空则回退 SIP_TRUNK_ADDRESS 主机段；两者皆空时整体跳过注册（绝不建放行任意外部的 trunk）。
SIP_INBOUND_ALLOWED_ADDRESSES = _csv("SIP_INBOUND_ALLOWED_ADDRESSES")
SIP_INBOUND_ALLOWED_NUMBERS = _csv("SIP_INBOUND_ALLOWED_NUMBERS")  # 空=不限

# outbound trunk（livekit-sip → Asterisk 出局回 PSTN）：SIP_OUTBOUND_ADDRESS 留空则不建。
SIP_OUTBOUND_NAME = os.getenv("SIP_OUTBOUND_NAME", "asterisk-outbound")
SIP_OUTBOUND_ADDRESS = os.getenv("SIP_OUTBOUND_ADDRESS", "")  # 空=跳过 outbound
SIP_OUTBOUND_NUMBERS = _csv("SIP_OUTBOUND_NUMBERS")
SIP_OUTBOUND_TRANSPORT = os.getenv("SIP_OUTBOUND_TRANSPORT", "udp")

# callee dispatch（room_prefix=""、randomize=false；To 用户部分==Java 创建的 roomName）。
SIP_DISPATCH_NAME = os.getenv("SIP_DISPATCH_NAME", "smartcall-callee")
SIP_DISPATCH_ROOM_PREFIX = os.getenv("SIP_DISPATCH_ROOM_PREFIX", "")
SIP_DISPATCH_RANDOMIZE = _bool("SIP_DISPATCH_RANDOMIZE", False)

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
