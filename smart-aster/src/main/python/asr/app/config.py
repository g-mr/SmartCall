"""配置模型与加载：YAML 文件 + ``ASRWS_*`` 环境变量覆盖。

环境变量按 dataclass 字段路径映射，双下划线分隔层级，例如::

    ASRWS_SERVER__PORT=8091
    ASRWS_BACKEND__BASE_URL=http://10.0.0.21:8000/v1
    ASRWS_MODEL__DEFAULT_MODEL=Qwen/Qwen3-ASR-1.7B
    ASRWS_BACKEND__API_KEY=EMPTY

标量按字段声明类型转换，``dict`` / ``list`` 字段按 JSON 解析。加载优先级：
内置默认值 < ``config/asr.yaml`` < ``ASRWS_*`` 环境变量 < 命令行参数。
"""

from __future__ import annotations

import dataclasses
import json
import logging
import os
from dataclasses import dataclass, field, fields, is_dataclass
from typing import Any, Dict, List, Optional, get_type_hints

import yaml

log = logging.getLogger("asr.config")

ENV_PREFIX = "ASRWS_"


# ─────────────────────────── 分节配置 ───────────────────────────


@dataclass
class ServerConfig:
    """WebSocket 服务端运行参数"""

    host: str = "0.0.0.0"
    # 与 v3ws(8090) 错开，避免同机部署端口冲突
    port: int = 8091
    # 百炼 Omni Realtime 官方路径；Java SDK 直接拼接 ?model=，故默认接受任意路径
    path: str = "/api-ws/v1/realtime"
    accept_any_path: bool = True
    # 并发会话闸门：超出后以 1013(Try Again Later) 拒绝握手
    max_sessions: int = 64
    # 单条上行 WS 文本帧上限（字节）。Java 侧每帧 3200 字节 PCM，Base64 后约 4.3KB
    max_message_bytes: int = 4 * 1024 * 1024
    log_level: str = "INFO"


@dataclass
class ModelConfig:
    """模型与音频规格（对齐 DashScopeProperty.AsrOption 的默认值）"""

    # 上游 Qwen3-ASR 推理服务注册/暴露的模型名，也是适配层请求上游时使用的唯一模型名。
    # 无论 Java 侧握手 ?model= 填什么（如 qwen3-asr-flash-realtime），一律改用本项请求上游，
    # 杜绝客户端名与内网注册名不一致而 404。部署侧由 .env 的 SERVED_MODEL 注入。
    default_model: str = "Qwen/Qwen3-ASR-1.7B"
    # 上行 PCM 采样率。DashScopeProperty.AsrOption.sampleRate 默认 8000（电话 VoIP 场景），
    # Java 侧把话机音频原样 Base64 上送，故这里必须与实际采样率一致，否则转写会变速/失真。
    # session.update 若携带采样率会逐会话覆盖此默认值。
    input_sample_rate: int = 8000
    # Qwen3-ASR 内部按 16kHz 特征提取，转写前统一把上行音频重采样到该速率再封装 WAV。
    # 设为 0 表示不重采样（按原始采样率直接送模型）。
    transcribe_sample_rate: int = 16000
    # 默认转写语言提示（DashScopeProperty.AsrOption.language 默认 zh）。
    # Qwen3-ASR 接受 "Chinese"/"English" 等英文语种名，或 None 自动检测；此处保留 zh→Chinese 映射。
    language: str = "zh"
    # 默认热词/语境偏置文本（对应 AsrOption.corpusText）；session.update 携带时覆盖
    corpus_text: str = ""


@dataclass
class BackendConfig:
    """Qwen3-ASR 推理后端（``openai_http`` 适配 vLLM 等 OpenAI 兼容端点）"""

    provider: str = "openai_http"
    # 内网 Qwen3-ASR vLLM 服务地址，例如 http://10.0.0.21:8000/v1
    base_url: str = "http://127.0.0.1:8000/v1"
    # OpenAI 兼容 Chat Completions 端点（Qwen3-ASR vLLM 走多模态 chat）
    endpoint: str = "/chat/completions"
    api_key: str = "EMPTY"
    connect_timeout_s: float = 10.0
    # 单句转写读超时。整句通常 <2s，留足余量避免长音频被误判卡死
    timeout_s: float = 60.0
    # 生成参数：Qwen3-ASR 官方推荐贪心解码（temperature≈0.01）
    temperature: float = 0.01
    max_tokens: int = 512
    # 是否以 stream=true 请求上游并解析 SSE 文本增量（Qwen3-ASR vLLM 支持流式）。
    # 关闭则一次性拿整句结果（无中间预览，仅影响 .text 事件，不影响 .completed）。
    stream: bool = True
    # 用户音频入参风格（与内网推理服务约定一致）：
    #   audio_url   → vLLM/Qwen3-ASR 官方示例 {"type":"audio_url","audio_url":{"url":"data:audio/wav;base64,.."}}
    #   input_audio → OpenAI 原生 {"type":"input_audio","input_audio":{"data":<裸 wav-base64>,"format":"wav"}}
    #   dashscope   → 阿里云百炼 {"type":"input_audio","input_audio":{"data":"data:;base64,<wav-base64>","format":"wav"}}
    audio_input_style: str = "audio_url"
    # 请求体额外字段（透传，优先级最高，可覆盖上面任何键）
    extra_body: Dict[str, Any] = field(default_factory=dict)
    # 是否剥离模型输出里的语种标记/富文本 token（Qwen3-ASR 可能返回 "<|zh|>文本" 之类）
    strip_language_tag: bool = True
    # 单后端并发请求上限（保护 GPU，超出则在本进程内排队）
    max_concurrent_requests: int = 32
    # ---- 仅 provider=mock 时生效（无 GPU 联调）----
    mock_text: str = "你好，这是内网 Qwen3-ASR 适配层的联调转写结果。"
    mock_first_token_ms: int = 150


@dataclass
class VadConfig:
    """服务端 VAD（Java 侧 enableTurnDetection=true，强依赖 speech_started/completed 断句）"""

    # auto: 依次探测 silero → webrtc → energy
    provider: str = "auto"
    device: str = "cpu"
    # 以下为默认值，session.update 的 turn_detection 可逐会话覆盖
    threshold: float = 0.3
    # 断句静音时长（ms）。对应 AsrOption.maxEndSilence，默认 800
    silence_duration_ms: int = 800
    prefix_padding_ms: int = 200
    # 短于该时长的语音段视为噪声丢弃
    min_speech_ms: int = 250
    # 单句最长时长，超时强制断句（防止持续讲话/长噪卡住轮次）
    max_utterance_ms: int = 30000
    # 是否在说话过程中周期性下发中间转写（.text 事件的 stash），供 Java 侧打断检测。
    # 开启会更频繁地请求模型（每 partial_interval_ms 一次），GPU 压力大时可关闭。
    partial_enabled: bool = True
    partial_interval_ms: int = 900
    # energy 回退实现的 RMS 阈值（16bit 幅值）
    energy_threshold: int = 420


@dataclass
class AsrConfig:
    """转写行为"""

    # 单句转写硬超时（ms），超时后本句无转写（下发 failed），不影响后续通话
    timeout_ms: int = 8000


@dataclass
class AdapterConfig:
    """适配层根配置"""

    server: ServerConfig = field(default_factory=ServerConfig)
    model: ModelConfig = field(default_factory=ModelConfig)
    backend: BackendConfig = field(default_factory=BackendConfig)
    vad: VadConfig = field(default_factory=VadConfig)
    asr: AsrConfig = field(default_factory=AsrConfig)


# ─────────────────────────── 加载与覆盖 ───────────────────────────


def _resolved_types(dc_type: Any) -> Dict[str, Any]:
    """取 dataclass 字段的真实类型（``from __future__ import annotations`` 下 field.type 为字符串）"""
    try:
        return get_type_hints(dc_type)
    except Exception as exc:  # pragma: no cover
        raise TypeError(f"无法解析 {dc_type.__name__} 的字段类型: {exc}") from exc


def _build(dc_type: Any, raw: Any) -> Any:
    """按 dataclass 声明把原始 dict 转换为实例，未知键忽略并告警"""
    if raw is None:
        return dc_type()
    if not isinstance(raw, dict):
        raise ValueError(f"{dc_type.__name__} 配置节必须是映射结构, 实际为 {type(raw).__name__}")
    known = {f.name for f in fields(dc_type)}
    unknown = set(raw) - known
    if unknown:
        log.warning("[asr] 配置节 %s 存在未知键, 已忽略: %s", dc_type.__name__, sorted(unknown))
    return dc_type(**{k: v for k, v in raw.items() if k in known})


def _coerce(value: str, target: Any) -> Any:
    """把环境变量字符串按目标类型转换"""
    if target is bool or target == Optional[bool]:
        return value.strip().lower() in ("1", "true", "yes", "on")
    if target in (int, float):
        return target(value)
    if target == Optional[int]:
        return int(value) if value.strip() else None
    if target == Optional[float]:
        return float(value) if value.strip() else None
    if target in (str, Any) or target == Optional[str]:
        return value
    try:
        return json.loads(value)
    except json.JSONDecodeError as exc:
        raise ValueError(f"环境变量值需为合法 JSON: {value!r}") from exc


def _apply_env(cfg: AdapterConfig) -> None:
    """按 ``ASRWS_<SECTION>__<FIELD>`` 覆盖配置"""
    sections = {f.name: getattr(cfg, f.name) for f in fields(AdapterConfig) if is_dataclass(getattr(cfg, f.name))}
    for env_key, env_val in os.environ.items():
        if not env_key.startswith(ENV_PREFIX) or env_val == "":
            continue
        path = env_key[len(ENV_PREFIX):].lower().split("__")
        if len(path) != 2 or path[0] not in sections:
            log.warning("[asr] 忽略无法识别的环境变量: %s", env_key)
            continue
        section = sections[path[0]]
        hints = _resolved_types(type(section))
        if path[1] not in hints:
            log.warning("[asr] 忽略未知配置项: %s", env_key)
            continue
        try:
            setattr(section, path[1], _coerce(env_val, hints[path[1]]))
        except (ValueError, TypeError) as exc:
            raise ValueError(f"环境变量 {env_key} 解析失败: {exc}") from exc
        log.info("[asr] 环境变量覆盖 %s.%s", path[0], path[1])


def load_config(path: Optional[str] = None) -> AdapterConfig:
    """加载配置：默认查找 ``config/asr.yaml``，随后应用环境变量覆盖"""
    candidates: List[str] = []
    if path:
        candidates.append(path)
    env_path = os.environ.get("ASRWS_CONFIG")
    if env_path:
        candidates.append(env_path)
    here = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    candidates.append(os.path.join(here, "config", "asr.yaml"))

    raw: Dict[str, Any] = {}
    used: Optional[str] = None
    for candidate in candidates:
        if candidate and os.path.isfile(candidate):
            with open(candidate, "r", encoding="utf-8") as fp:
                loaded = yaml.safe_load(fp) or {}
            if not isinstance(loaded, dict):
                raise ValueError(f"配置文件根节点必须是映射结构: {candidate}")
            raw = loaded
            used = candidate
            break
    if path and used is None:
        raise FileNotFoundError(f"配置文件不存在: {path}")

    section_types = _resolved_types(AdapterConfig)
    cfg = AdapterConfig(**{name: _build(section_types[name], raw.get(name)) for name in section_types})
    _apply_env(cfg)
    log.info("[asr] 配置加载完成, 来源=%s, 后端=%s, 并发上限=%s",
             used or "内置默认值", cfg.backend.provider, cfg.server.max_sessions)
    return cfg


def to_dict(cfg: AdapterConfig) -> Dict[str, Any]:
    """导出为可打印字典（后端 API KEY 脱敏）"""
    data = dataclasses.asdict(cfg)
    data["backend"]["api_key"] = "***" if data.get("backend", {}).get("api_key") else ""
    return data
