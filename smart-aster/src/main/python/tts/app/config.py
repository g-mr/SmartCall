"""配置模型与加载：YAML 文件 + ``TTSWS_*`` 环境变量覆盖。

环境变量按 dataclass 字段路径映射，双下划线分隔层级，例如::

    TTSWS_SERVER__PORT=8092
    TTSWS_BACKEND__BASE_URL=http://10.0.0.22:8000/v1
    TTSWS_MODEL__DEFAULT_MODEL=Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice
    TTSWS_MODEL__DEFAULT_VOICE=Vivian
    TTSWS_BACKEND__API_KEY=EMPTY

标量按字段声明类型转换，``dict`` / ``list`` 字段按 JSON 解析。加载优先级：
内置默认值 < ``config/tts.yaml`` < ``TTSWS_*`` 环境变量 < 命令行参数。
"""

from __future__ import annotations

import dataclasses
import json
import logging
import os
from dataclasses import dataclass, field, fields, is_dataclass
from typing import Any, Dict, List, Optional, get_type_hints

import yaml

log = logging.getLogger("tts.config")

ENV_PREFIX = "TTSWS_"


# ─────────────────────────── 分节配置 ───────────────────────────


@dataclass
class ServerConfig:
    """WebSocket 服务端运行参数"""

    host: str = "0.0.0.0"
    # 与 v3ws(8090)、asr(8091) 错开，同机部署互不冲突
    port: int = 8092
    # 百炼 Qwen-TTS Realtime 官方路径；Java SDK 直接拼接 ?model=，故默认接受任意路径
    path: str = "/api-ws/v1/realtime"
    accept_any_path: bool = True
    # 并发会话闸门：超出后以 1013(Try Again Later) 拒绝握手
    max_sessions: int = 64
    # 单条上行 WS 文本帧上限（字节）。TTS 上行主要是文本指令，帧很小
    max_message_bytes: int = 4 * 1024 * 1024
    log_level: str = "INFO"


@dataclass
class ModelConfig:
    """模型与音频规格（对齐 DashScopeProperty.TtsOption 的默认值）"""

    # 上游 Qwen3-TTS 推理服务注册/暴露的模型名，也是适配层请求上游时使用的模型名。
    # 无论 Java 侧握手 ?model= 填什么（如 qwen3-tts-flash-realtime），一律改用本项请求上游。
    default_model: str = "Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice"
    # 默认音色。Qwen3-TTS CustomVoice 内置音色名形如 Vivian / Ryan / Aiden（首字母大写），
    # 与百炼 Qwen-TTS 的 Cherry / Ethan 不同——Java 侧传来的 voice 经 backend.voice_map 映射后使用，
    # 未命中映射且为空时回退到本项。
    default_voice: str = "Vivian"
    # 音色映射：把 Java 侧（百炼）音色名映射为内网 Qwen3-TTS 音色名。
    # 例如 {"Cherry": "Vivian", "Ethan": "Ryan"}；留空则原样透传 Java 传来的 voice。
    voice_map: Dict[str, str] = field(default_factory=dict)
    # Java 侧未下发采样率时的**输出**默认采样率。DashScopeProperty.TtsOption.sampleRate 默认 8000，
    # 电话框架 getSampleRate() 亦按此播放，故默认 8000；session.update 携带采样率时逐会话覆盖。
    output_sample_rate: int = 8000
    # 上游模型原生输出采样率。Qwen3-TTS 固定 24kHz（vLLM-Omni Speech API 文档明确）；
    # 适配层据此把音频重采样到 output_sample_rate 再下发。
    model_sample_rate: int = 24000
    # 合成语言提示（Qwen3-TTS 接受 Auto/Chinese/English/... ）；留空则由模型自动判定
    language: str = "Auto"
    # TTS 任务类型：CustomVoice(内置音色) / VoiceDesign(自然语言描述音色) / Base(音色克隆)
    task_type: str = "CustomVoice"
    # 语音风格/情感指令（对应 Qwen3-TTS instructions），可选
    instructions: str = ""


@dataclass
class BackendConfig:
    """Qwen3-TTS 推理后端

    ``openai_speech`` : 对接内网 vLLM-Omni 的 OpenAI 兼容 ``/v1/audio/speech``（返回二进制音频，生产首选）
    ``sse``           : 对接以 HTTP SSE 流式返回 Base64 音频增量的端点（DashScope 兼容 / 自建 FastAPI 包装）
    ``mock``          : 本地回环生成正弦音，无需模型即可验证 WebSocket 协议时序
    """

    provider: str = "openai_speech"
    # 内网 Qwen3-TTS 服务地址。vLLM-Omni 部署示例：
    #   vllm serve Qwen/Qwen3-TTS-12Hz-1.7B-CustomVoice --omni --port 8000 --trust-remote-code
    # 则此处填 http://<内网IP>:8000/v1
    base_url: str = "http://127.0.0.1:8000/v1"
    # OpenAI 兼容语音合成端点（Qwen3-TTS vLLM-Omni 走 /v1/audio/speech）
    endpoint: str = "/audio/speech"
    api_key: str = "EMPTY"
    connect_timeout_s: float = 10.0
    # 单次合成读超时。整句合成通常 <3s，留足余量
    timeout_s: float = 120.0
    # 请求上游时的音频格式：pcm(裸流，适配层自行重采样/切帧，**推荐**) / wav
    # ⚠ Java 框架层会再封 WAV 头，故务必用 pcm；若上游只会返回 wav，适配层会自动剥离 RIFF 头。
    response_format: str = "pcm"
    # 语速：把 Java 的 speechRate(0.5~2.0) 映射为上游 speed(0.25~4.0)。为 0 表示不下发 speed。
    speed: float = 1.0
    # 最大生成 token（Qwen3-TTS 默认 2048）
    max_new_tokens: int = 2048
    # 是否把 Java 的 volume(0~100) 作为数字增益在适配层施加（上游 REST API 无 volume 参数）。
    # 50 → 1.0x（原音量），100 → 2.0x，0 → 静音；施加时做削波保护。
    apply_volume: bool = True
    # 是否把 Java 的 pitchRate 透传给上游（Qwen3-TTS REST API 无 pitch 参数，默认忽略并告警）。
    apply_pitch: bool = False
    # 请求体额外字段（透传，优先级最高，可覆盖上面任何键）
    extra_body: Dict[str, Any] = field(default_factory=dict)
    # 单后端并发请求上限：保护 GPU，超出的合成请求在本进程内排队
    max_concurrent_requests: int = 16
    # ---- 仅 provider=sse 时生效 ----
    # SSE 音频增量在响应 JSON 中的取值路径候选（防御式多形态解析，命中即用）
    sse_audio_field: str = "delta"
    # ---- 仅 provider=mock 时生效（无 GPU 联调）----
    # mock 生成的正弦音频率(Hz)与每秒音频对应的合成时延(ms)，用于模拟流式节奏
    mock_tone_hz: int = 440
    mock_realtime_factor: float = 0.0  # >0 时按音频时长的该比例 sleep 模拟生成耗时；0 表示尽快返回


@dataclass
class TtsConfig:
    """合成与下发行为"""

    # 下发给 Java 的每个 response.audio.delta 分片时长（ms）。
    # 上游 REST 一次性返回整段音频时，按此切片成多个小帧下发，避免单帧过大、贴近流式播放。
    chunk_ms: int = 100
    # 单次合成硬超时（ms）：超时后本次下发 error，不影响后续通话
    timeout_ms: int = 20000
    # 是否按真实时长节奏下发分片（每片间 sleep 对应时长）。生产建议 false（尽快下发，播放节奏由
    # Java 侧 AudioPacer 控制）；true 仅用于联调时观察"边合成边播"的效果。
    pace_realtime: bool = False


@dataclass
class AdapterConfig:
    """适配层根配置"""

    server: ServerConfig = field(default_factory=ServerConfig)
    model: ModelConfig = field(default_factory=ModelConfig)
    backend: BackendConfig = field(default_factory=BackendConfig)
    tts: TtsConfig = field(default_factory=TtsConfig)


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
        log.warning("[tts] 配置节 %s 存在未知键, 已忽略: %s", dc_type.__name__, sorted(unknown))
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
    """按 ``TTSWS_<SECTION>__<FIELD>`` 覆盖配置"""
    sections = {f.name: getattr(cfg, f.name) for f in fields(AdapterConfig) if is_dataclass(getattr(cfg, f.name))}
    for env_key, env_val in os.environ.items():
        if not env_key.startswith(ENV_PREFIX) or env_val == "":
            continue
        path = env_key[len(ENV_PREFIX):].lower().split("__")
        if len(path) != 2 or path[0] not in sections:
            log.warning("[tts] 忽略无法识别的环境变量: %s", env_key)
            continue
        section = sections[path[0]]
        hints = _resolved_types(type(section))
        if path[1] not in hints:
            log.warning("[tts] 忽略未知配置项: %s", env_key)
            continue
        try:
            setattr(section, path[1], _coerce(env_val, hints[path[1]]))
        except (ValueError, TypeError) as exc:
            raise ValueError(f"环境变量 {env_key} 解析失败: {exc}") from exc
        log.info("[tts] 环境变量覆盖 %s.%s", path[0], path[1])


def load_config(path: Optional[str] = None) -> AdapterConfig:
    """加载配置：默认查找 ``config/tts.yaml``，随后应用环境变量覆盖"""
    candidates: List[str] = []
    if path:
        candidates.append(path)
    env_path = os.environ.get("TTSWS_CONFIG")
    if env_path:
        candidates.append(env_path)
    here = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    candidates.append(os.path.join(here, "config", "tts.yaml"))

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
    log.info("[tts] 配置加载完成, 来源=%s, 后端=%s, 并发上限=%s",
             used or "内置默认值", cfg.backend.provider, cfg.server.max_sessions)
    return cfg


def to_dict(cfg: AdapterConfig) -> Dict[str, Any]:
    """导出为可打印字典（后端 API KEY 脱敏）"""
    data = dataclasses.asdict(cfg)
    data["backend"]["api_key"] = "***" if data.get("backend", {}).get("api_key") else ""
    return data
