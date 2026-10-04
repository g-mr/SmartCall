"""用户语音转写（ASR）插件：对应 ``conversation.item.input_audio_transcription.completed``。

Java 侧对转写结果的依赖非常强，缺失将导致：

* 通话记录中用户侧音文对账丢失（``RealtimeCallSession.handleUserTranscript``）；
* 关键字型技能拦截器（``interceptUserText``）全链路失效；
* 静默监控无法复位（``idleCount`` 不清零）。

Qwen3-Omni 是端对端多模态模型，**原生自带 ASR 能力**，因此本适配层不引入任何外部转写
模型（FunASR / Whisper 等）：默认直接复用内网 Omni 推理后端，多跑一次「只转写、不作答」
的纯文本生成即可拿到用户侧转写，零额外依赖、零额外模型。

===========  ==========================================================
provider   说明
===========  ==========================================================
``omni``     复用内网 Omni 模型转写（默认，端对端能力，无外部依赖）
``none``     关闭转写（此时建议开启 ``history.keep_user_audio``）
===========  ==========================================================
"""

from __future__ import annotations

import abc
import logging
import re
from typing import Optional

from ..config import AdapterConfig

log = logging.getLogger("v3ws.asr")

# 部分模型会在转写里夹带富文本标签（语言/情绪/事件），下发前需剔除
_RICH_TOKEN = re.compile(r"<\|[^|]{1,32}\|>")

# Omni 复用为 ASR 时偶尔不转写而“续写对话”，在结果前带上角色前缀（如 "Assistant: 嗯。"）。
# 该前缀会随用户转写落到历史与 Java 侧音文对账，需在清洗时剔除
_ROLE_PREFIX = re.compile(r"^\s*(?:assistant|user|system|bot|助手|机器人|用户)\s*[:\uff1a]\s*", re.IGNORECASE)


class Transcriber(abc.ABC):
    """转写器接口（实现必须线程安全，推理不得阻塞事件循环）"""

    name = "abstract"

    @abc.abstractmethod
    async def transcribe(self, pcm: bytes, sample_rate: int) -> str:
        """整句转写：入参为一句话 PCM16 单声道，返回文本（无有效语音时返回空串）"""

    async def close(self) -> None:
        """释放资源"""


class NullTranscriber(Transcriber):
    """关闭转写"""

    name = "none"

    async def transcribe(self, pcm: bytes, sample_rate: int) -> str:
        return ""


class OmniTranscriber(Transcriber):
    """复用内网 Omni 模型做转写（``backend.transcribe``）

    Omni 端对端自带 ASR，这里只是让同一个模型多跑一次「只转写、不作答」的纯文本生成，
    无需任何外部 ASR 模型或依赖。转写请求本身不阻塞事件循环（后端为异步 HTTP 调用）。
    """

    name = "omni"

    def __init__(self, backend, sample_rate: int, language: str = "zh") -> None:  # noqa: ANN001 - 避免与 backend 循环导入
        self._backend = backend
        self._sample_rate = sample_rate
        self._language = language or "zh"

    async def transcribe(self, pcm: bytes, sample_rate: int) -> str:
        if not pcm:
            return ""
        try:
            text = await self._backend.transcribe(pcm, sample_rate, self._language)
        except NotImplementedError:
            log.warning("[v3ws] 后端不支持复用为 ASR, 本句无转写")
            return ""
        except Exception as exc:  # noqa: BLE001 - 转写失败不得影响通话，退化为无转写
            log.warning("[v3ws] omni ASR 转写失败: %s", exc)
            return ""
        return _clean(text)


def create_transcriber(cfg: AdapterConfig, backend=None) -> Transcriber:  # noqa: ANN001
    """按配置构建转写器；仅支持 ``omni`` / ``none``，异常一律降级为不转写并告警（服务仍可通话）"""
    provider = (cfg.asr.provider or "omni").strip().lower()
    if provider in ("", "none", "off"):
        log.info("[v3ws] 未启用 ASR: 用户侧转写事件不会下发, 建议开启以支撑通话记录与关键字技能")
        return NullTranscriber()
    if provider == "omni":
        if backend is None:
            log.error("[v3ws] asr.provider=omni 需要推理后端实例, 降级为不转写")
            return NullTranscriber()
        log.info("[v3ws] ASR 复用内网 Omni 模型（端对端能力, 无外部依赖）")
        return OmniTranscriber(backend, cfg.model.input_sample_rate, cfg.asr.language)
    log.error("[v3ws] 未知 ASR provider: %s, 降级为不转写（仅支持 omni / none）", provider)
    return NullTranscriber()


def _clean(text: Optional[str]) -> str:
    if not text:
        return ""
    cleaned = _RICH_TOKEN.sub("", text).strip()
    # 剔除模型误带的角色前缀（可能多层嵌套，如 "Assistant: User: ..."，最多剥几次）
    for _ in range(3):
        stripped = _ROLE_PREFIX.sub("", cleaned).strip()
        if stripped == cleaned:
            break
        cleaned = stripped
    return cleaned
