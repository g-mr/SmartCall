"""配置模型与加载：YAML 文件 + ``V3WS_*`` 环境变量覆盖。

环境变量按 dataclass 字段路径映射，双下划线分隔层级，例如::

    V3WS_SERVER__PORT=8090
    V3WS_BACKEND__BASE_URL=http://10.0.0.11:8091/v1
    V3WS_MODEL__DEFAULT_MODEL=Qwen/Qwen3-Omni-30B-A3B-Instruct

标量按字段声明类型转换，``dict`` / ``list`` 字段按 JSON 解析。
"""

from __future__ import annotations

import dataclasses
import json
import logging
import os
from dataclasses import dataclass, field, fields, is_dataclass
from typing import Any, Dict, List, Optional, get_type_hints

import yaml

log = logging.getLogger("v3ws.config")

ENV_PREFIX = "V3WS_"


# ─────────────────────────── 分节配置 ───────────────────────────


@dataclass
class ServerConfig:
    """WebSocket 服务端运行参数"""

    host: str = "0.0.0.0"
    port: int = 8090
    # 百炼 Omni 官方路径；Java SDK 直接拼接 ?model=，故默认接受任意路径
    path: str = "/api-ws/v1/realtime"
    accept_any_path: bool = True
    # 并发会话闸门：超出后以 1013(Try Again Later) 拒绝握手
    max_sessions: int = 32
    # 会话空闲超时（秒）：无任何上行音频与事件即回收
    session_idle_timeout_s: float = 900.0
    # 单条上行 WS 文本帧上限（字节），音频帧 Base64 后约为原始 1.34 倍
    max_message_bytes: int = 4 * 1024 * 1024
    log_level: str = "INFO"


@dataclass
class ModelConfig:
    """模型与音频规格（对齐 BailianRealtimeOmniV3Adapter 的固定采样率）"""

    # 上游推理服务注册/暴露的模型名，也是适配层请求上游时使用的唯一模型名。
    # 部署侧由 .env 的 SERVED_MODEL 注入（docker-compose 映射为 V3WS_MODEL__DEFAULT_MODEL）。
    default_model: str = "Qwen/Qwen3-Omni-30B-A3B-Instruct"
    # 上行 PCM 采样率（Java 侧已将 8kHz 电话音频 2 倍升采样至 16kHz）
    input_sample_rate: int = 16000
    # 下行 PCM 目标采样率**默认值**。实际下行采样率以 Java 侧 session.update 协商值为准：
    #   · BailianRealtimeAdapter(Omni 系列，电话直连话路) 声明 audio.output.format.sample_rate=8000，
    #     播放器 source=target=8000 不再二次重采样 → 适配层须回 8000Hz PCM；
    #   · BailianRealtimeOmniV3Adapter 不带该嵌套声明（内部固定 24000）→ 回退到此默认 24000。
    # 协商逻辑见 SessionState.merge / ResponseRunner(out_rate)。此默认值同时充当后端源采样率兜底，
    # 与 Qwen3-Omni Code2Wav 原生 24kHz 一致，故保持 24000 不要改。
    output_sample_rate: int = 24000
    # 上游模型**实际产出**音频的源采样率，用于把后端音频重采样到 output_sample_rate。
    # None（默认）= 自动从每段 WAV 的 RIFF/fmt 头检测真实源率，并让流式续帧（无头裸 PCM）
    #   继承首帧检测到的源率。这是「回复语音低沉、缓慢（像放慢的粗嗓）」的根因修复：
    #   vLLM-Omni 流式只在**首帧**带 WAV 头，续帧是无头裸 PCM；若续帧一律按 output_sample_rate
    #   兜底，就会漏掉重采样——当模型真实源率高于 24kHz（如 48kHz）时，续帧被当成 24kHz 直接播放，
    #   听感即为半速、低八度。仅当上游返回**裸 PCM 且从不带 WAV 头**、自动检测拿不到源率时，
    #   才需在此显式填写真实值（如 48000）；填错会导致整体变调变速，务必与推理侧实际输出一致。
    backend_audio_sample_rate: Optional[int] = None
    # 默认音色（session.update 未携带 voice 时使用）
    voice: str = "Chelsie"

    def resolve(self, requested: Optional[str]) -> str:
        """上游模型名一律取 ``default_model``（部署侧 SERVED_MODEL），忽略客户端传来的模型名。

        适配层是内网模型的统一入口：无论 Java 智能体、探针还是任意 OpenAI Realtime 客户端
        在 ``?model=`` 或 ``session.update`` 里填什么（如 ``qwen3-omni-flash-realtime``），
        实际请求上游时都用 ``default_model``，杜绝客户端名与内网注册名不一致而 404。
        ``requested`` 仅用于会话日志留痕（``model=<客户端名>→<default_model>``），不参与决策。
        """
        return self.default_model


@dataclass
class BackendConfig:
    """推理后端（``openai_http`` 适配 vLLM-Omni / SGLang 等 OpenAI 兼容端点）"""

    provider: str = "openai_http"
    base_url: str = "http://127.0.0.1:8091/v1"
    endpoint: str = "/chat/completions"
    api_key: str = "EMPTY"
    connect_timeout_s: float = 10.0
    timeout_s: float = 180.0
    # 生成参数
    temperature: float = 0.4
    top_p: float = 0.8
    max_tokens: int = 1024
    repetition_penalty: float = 1.0
    seed: Optional[int] = None
    # 请求体额外字段（透传，如 {"chat_template_kwargs": {"enable_thinking": false}}）
    extra_body: Dict[str, Any] = field(default_factory=dict)
    # 是否把客户端注册的 tools 透传给推理服务并以 tool_choice=auto 启用 Function Calling。
    # vLLM 系推理服务须 serve 时加 --enable-auto-tool-choice --tool-call-parser，
    # 否则携带 tools 的请求会被直接 400（"auto" tool choice requires ...）；
    # 内网推理服务未加该参数或模型工具能力未验证时置 false 降级为普通对话，
    # 语音链路不再被技能注册阻断（代价：Java 侧技能不再触发）
    tools_enabled: bool = True
    # 音频合成参数 audio{voice,format=wav,language=zh} 现由 openai_http._build_payload 在每个
    # wants_audio 轮次无条件注入（voice 取 session.update 的 voice，空则回退 model.voice），
    # 不再有 audio_param/audio_format 开关；音色与语言另经顶层 additional_information 透传。
    # 用户音频入参风格（默认 audio_url 面向自部署 vLLM-Omni；连百炼须改 dashscope）：
    #   audio_url   → vLLM-Omni data-url {"type":"audio_url","audio_url":{"url":"data:audio/wav;base64,.."}}
    #   input_audio → OpenAI 原生 {"type":"input_audio","input_audio":{"data":<裸 wav-base64>,"format":"wav"}}
    #   dashscope   → 阿里云百炼 {"type":"input_audio","input_audio":{"data":"data:;base64,<wav-base64>","format":"wav"}}
    audio_input_style: str = "audio_url"
    # 单后端并发请求上限（保护 GPU，超出则在会话内排队）
    max_concurrent_requests: int = 32
    # mock 后端参数（无 GPU 联调用）
    mock_text: str = "您好，这里是内网 Qwen3-Omni 适配层联调回复，协议链路已打通。"
    mock_first_audio_ms: int = 200
    mock_realtime_factor: float = 0.5
    # mock 下行音频素材（16bit WAV，为空则合成提示音）
    mock_wav_file: str = ""
    # mock 工具调用触发词：用户文本包含该子串即请求调用首个工具（为空则不触发）
    mock_tool_trigger: str = ""


@dataclass
class VadConfig:
    """服务端 VAD（Java 侧强依赖 speech_started / speech_stopped 驱动打断与轮次）"""

    # auto: 依次探测 silero → webrtc → energy
    provider: str = "auto"
    device: str = "cpu"
    # 以下为默认值，session.update 的 turn_detection 可逐会话覆盖
    threshold: float = 0.5
    silence_duration_ms: int = 700
    prefix_padding_ms: int = 300
    interrupt_response: bool = True
    # 短于该时长的语音段视为噪声丢弃
    min_speech_ms: int = 250
    # 机器人播放期的打断护栏时长：声学回声只可能在下行播放期间窜入上行，此窗口内要求
    # 更长的持续语音才认定为真实打断（抑制回声误触发）；0 表示与 min_speech_ms 一致
    barge_in_min_speech_ms: int = 600
    # 单句最长时长，超时强制断句（防止长噪/持续讲话卡住轮次）
    max_utterance_ms: int = 30000
    # energy 回退实现的 RMS 阈值（16bit 幅值）；检测窗口由各引擎自行固定
    # （silero v5 @16kHz = 512 采样点，webrtc = 30ms），不可配
    energy_threshold: int = 420


@dataclass
class AsrConfig:
    """用户语音转写（对应 conversation.item.input_audio_transcription.completed）

    Qwen3-Omni 端对端自带 ASR，默认复用推理后端（``provider=omni``）跑一次纯文本生成，
    不引入任何外部转写模型或依赖。
    """

    # omni（默认，复用内网 Omni 模型转写）| none（关闭转写）
    provider: str = "omni"
    # 转写语言提示，透传给后端 transcribe
    language: str = "zh"
    # 转写先于 response.created 下发的最长等待（让 Java 关键字拦截器有机会抢跑取消）
    pre_response_wait_ms: int = 600
    # 转写总超时，超时后继续在后台跑，出结果再补发
    timeout_ms: int = 5000


@dataclass
class AnnounceConfig:
    """系统播报（response.create.instructions）行为"""

    # Java 侧 speakText 的固定前缀，命中即进入「原文朗读」模式
    verbatim_prefixes: List[str] = field(
        default_factory=lambda: [
            "系统播报：请一字不差地朗读以下文字给用户，不要回答、添加、修改或省略任何内容：",
        ]
    )
    verbatim_system_prompt: str = (
        "你是电话语音播报引擎。请把用户给出的文字一字不差地朗读出来，"
        "不要回答、不要解释、不要增删或改写任何内容。"
    )
    instruction_system_prompt: str = (
        "你是电话客服坐席。请依据系统指令，结合已有对话上下文，"
        "用不超过两句话的口语化中文回应用户。"
    )


@dataclass
class HistoryConfig:
    """多模态对话历史"""

    # 保留的最近轮次数（一问一答为一轮），超出按 FIFO 丢弃，system 始终保留
    max_turns: int = 16
    # 历史轮次是否保留用户原始音频（显著增加 prefill 成本，无 ASR 时才建议开启）
    keep_user_audio: bool = False
    # 关闭音频留存且无转写时的占位文本
    user_audio_fallback_text: str = "[用户语音]"
    # 单轮用户音频上限（字节），超出截断尾部，防止异常长录音打爆显存
    max_audio_bytes_per_turn: int = 1_600_000


@dataclass
class OutputConfig:
    """下行音频投递策略"""

    # 近似实时节流：最多领先播放时钟 max_lead_ms，避免一次性灌满 Java AudioPacer
    pacing_enabled: bool = True
    pacing_max_lead_ms: int = 1500
    # 下发给客户端的音频分片时长（ms）
    delta_chunk_ms: int = 100
    # 重采样实现：soxr（需安装）/ linear（numpy 线性插值，兜底）
    resample_provider: str = "auto"


@dataclass
class AdapterConfig:
    """适配层根配置"""

    server: ServerConfig = field(default_factory=ServerConfig)
    model: ModelConfig = field(default_factory=ModelConfig)
    backend: BackendConfig = field(default_factory=BackendConfig)
    vad: VadConfig = field(default_factory=VadConfig)
    asr: AsrConfig = field(default_factory=AsrConfig)
    announce: AnnounceConfig = field(default_factory=AnnounceConfig)
    history: HistoryConfig = field(default_factory=HistoryConfig)
    output: OutputConfig = field(default_factory=OutputConfig)


# ─────────────────────────── 加载与覆盖 ───────────────────────────


def _resolved_types(dc_type: Any) -> Dict[str, Any]:
    """取 dataclass 字段的真实类型（``from __future__ import annotations`` 下 field.type 为字符串）"""
    try:
        return get_type_hints(dc_type)
    except Exception as exc:  # pragma: no cover - 仅在类型引用缺失时触发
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
        log.warning("[v3ws] 配置节 %s 存在未知键, 已忽略: %s", dc_type.__name__, sorted(unknown))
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
    # 容器与复杂类型统一按 JSON 解析
    try:
        return json.loads(value)
    except json.JSONDecodeError as exc:
        raise ValueError(f"环境变量值需为合法 JSON: {value!r}") from exc


def _apply_env(cfg: AdapterConfig) -> None:
    """按 ``V3WS_<SECTION>__<FIELD>`` 覆盖配置"""
    sections = {f.name: getattr(cfg, f.name) for f in fields(AdapterConfig) if is_dataclass(getattr(cfg, f.name))}
    for env_key, env_val in os.environ.items():
        if not env_key.startswith(ENV_PREFIX) or env_val == "":
            continue
        path = env_key[len(ENV_PREFIX) :].lower().split("__")
        if len(path) != 2 or path[0] not in sections:
            log.warning("[v3ws] 忽略无法识别的环境变量: %s", env_key)
            continue
        section = sections[path[0]]
        hints = _resolved_types(type(section))
        if path[1] not in hints:
            log.warning("[v3ws] 忽略未知配置项: %s", env_key)
            continue
        try:
            setattr(section, path[1], _coerce(env_val, hints[path[1]]))
        except (ValueError, TypeError) as exc:
            raise ValueError(f"环境变量 {env_key} 解析失败: {exc}") from exc
        log.info("[v3ws] 环境变量覆盖 %s.%s", path[0], path[1])


def load_config(path: Optional[str] = None) -> AdapterConfig:
    """加载配置：默认查找 ``config/adapter.yaml``，随后应用环境变量覆盖"""
    candidates: List[str] = []
    if path:
        candidates.append(path)
    env_path = os.environ.get("V3WS_CONFIG")
    if env_path:
        candidates.append(env_path)
    here = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    candidates.append(os.path.join(here, "config", "adapter.yaml"))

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
    log.info("[v3ws] 配置加载完成, 来源=%s, 后端=%s, 并发上限=%s", used or "内置默认值",
             cfg.backend.provider, cfg.server.max_sessions)
    return cfg


def to_dict(cfg: AdapterConfig) -> Dict[str, Any]:
    """导出为可打印字典（后端 API KEY 脱敏）"""
    data = dataclasses.asdict(cfg)
    data["backend"]["api_key"] = "***" if data.get("backend", {}).get("api_key") else ""
    return data
