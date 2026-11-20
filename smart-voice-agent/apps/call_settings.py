"""按通会话配置适配层：Java 权威快照 → LiveKit SDK 构造形状。

严格的 Java 会话配置由 :mod:`apps.session_contract` 的 ``SessionConfig`` 定义
（runtime 与 stt／llm／tts 各自分组、``extra=forbid``、``frozen``、凭证 ``SecretStr``）。
本模块**不重新发明该契约、不读任何 env、不做构造 fallback**（§6.5 L424、§10.4 L596），
只承担一件确定性的翻译工作——把已校验快照里的通用 runtime 参数转成 SDK 需要的形状：

  * 单位换算：runtime 一律以毫秒整数下发，SDK 的端点／打断／AEC 预热用秒浮点；
  * ``turn_handling`` 的 endpointing／interruption 子字典（沿用现网已验证的形状）；
  * 脱敏 ``summary``：只暴露 provider／snapshotId／模型名／音色，绝不含凭证。

不做无谓透传：VAD（``runtime.vad``）已是纯值，agent 直接读取；``turn_detection``
检测器是 SDK 对象，由 agent 依 ``runtime.endpointing.detector`` 构造，本模块只给纯
数据以便无 SDK 单测。预生成（``runtime.preemptive``）例外——SDK 以
``PreemptiveGenerationOptions(**{**session, **agent})`` 合并消费，**必须是字典**
（传布尔会 ``TypeError``），且 ``max_speech_duration`` 用秒，故由 :func:`preemptive_options`
翻译；候选读预算（``candidate_ttl_ms``／``max_unaccepted_bytes``）则由 agent 直接喂给
:class:`apps.candidate_gate.CandidateGate`（其校验区间与契约逐字对齐）。
"""

from __future__ import annotations

from typing import Any

from .session_contract import (
    ContractViolation,
    ModelConfig,
    RuntimeConfig,
    SessionConfig,
    parse_session_config,
)

__all__ = [
    "ContractViolation",
    "ModelConfig",
    "RuntimeConfig",
    "SessionConfig",
    "parse_session_config",
    "turn_handling",
    "aec_warmup_seconds",
    "preemptive_options",
    "summary",
]


def turn_handling(runtime: RuntimeConfig) -> dict[str, Any]:
    """把 runtime 的端点／打断参数翻译成 SDK ``turn_handling`` 子字典（ms→s）。

    形状沿用现网 agent 已对锁定 SDK 验证过的结构；``turn_detection`` 检测器实例
    由 agent 依 ``runtime.endpointing.detector`` 追加，此处只产出纯数据。
    是否允许打断（``runtime.interruption.enabled``）由 agent 在 Agent 层控制，
    本函数始终给出 interruption 参数，禁用时这些值不生效而已。
    """
    endpointing = runtime.endpointing
    intr = runtime.interruption
    return {
        "endpointing": {
            "min_delay": endpointing.min_delay_ms / 1000.0,
            "max_delay": endpointing.max_delay_ms / 1000.0,
        },
        "interruption": {
            "mode": intr.mode,  # Literal["vad"]
            "min_duration": intr.min_duration_ms / 1000.0,
            "min_words": intr.min_words,
            "resume_false_interruption": intr.resume_false_interruption,
            "false_interruption_timeout": intr.false_interruption_timeout_ms / 1000.0,
        },
    }


def aec_warmup_seconds(runtime: RuntimeConfig) -> float:
    """AEC 预热窗口：runtime 毫秒 → AgentSession 需要的秒。

    电话回声在话路侧已消除时 Java 会下发 0，避免框架默认预热期把开场白前几秒
    的用户音频替换成静音而完全不识别（§6.5，原 config.AEC_WARMUP_DURATION 语义）。
    """
    return runtime.aec.warmup_ms / 1000.0


def preemptive_options(runtime: RuntimeConfig) -> dict[str, Any]:
    """把 ``runtime.preemptive`` 翻译成 SDK ``preemptive_generation`` 选项字典。

    SDK 以 ``PreemptiveGenerationOptions(**{**session, **agent})`` 合并消费，必须是
    字典（传布尔会在解包处 ``TypeError``）；``max_speech_duration`` 用秒浮点，其余为
    纯值直传。读预算（``candidate_ttl_ms``／``max_unaccepted_bytes``）不在此——它们
    喂给应用侧 :class:`~apps.candidate_gate.CandidateGate`，不属 SDK 调度选项。
    """
    p = runtime.preemptive
    return {
        "enabled": p.enabled,
        "preemptive_tts": p.preemptive_tts,
        "max_speech_duration": p.max_speech_duration_ms / 1000.0,
        "max_retries": p.max_retries,
    }


def summary(session: SessionConfig) -> str:
    """脱敏一行摘要（日志串联用）：绝不含 api_key／token／appkey 等凭证。

    realtime 与 stt／llm／tts 互斥（见 SessionConfig 校验），取存在的一侧；
    模型槽只暴露 provider 与 model 名，音色可选。凭证字段在契约里即 ``repr=False``，
    这里也不主动读取，双重保证不回显（§10.4 L602）。
    """
    slots: list[str] = []
    if session.realtime is not None:
        rt = session.realtime
        slots.append(f"realtime={rt.provider}/{rt.model}")
    for kind in ("stt", "llm", "tts"):
        cfg: ModelConfig | None = getattr(session, kind)
        if cfg is not None:
            voice = f"@{cfg.voice}" if cfg.voice else ""
            slots.append(f"{kind}={cfg.provider}/{cfg.model}{voice}")
    return (
        f"snapshot={session.snapshotId} provider={session.provider} "
        f"tools={len(session.tools)} " + " ".join(slots)
    )
