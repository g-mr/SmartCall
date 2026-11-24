"""Build per-call SDK components through the selected adapter factories."""

from __future__ import annotations

from dataclasses import dataclass
from typing import TYPE_CHECKING

from livekit.agents import llm, stt, tts

from ..logging_utils import logger, redact_secrets
from ..session_contract import SessionConfig
from .registry import (DEFAULT_REGISTRY, ProviderRegistry, ProviderReturnType,
                       PrewarmFailure, UnknownProvider, _EXPECTED_TYPE, default_registry)

if TYPE_CHECKING:
    from ..resources import PipelineResources

_AUDIO_SLOT = {"stt": "input", "tts": "output", "llm": None}


@dataclass(frozen=True)
class Pipeline:
    stt: stt.STT
    llm: llm.LLM
    tts: tts.TTS


async def build_pipeline(
    session: SessionConfig,
    resources: "PipelineResources",
    *,
    registry: ProviderRegistry | None = None,
) -> Pipeline:
    """按会话快照的 stt／llm／tts 槽位，经注册键构建三件套（无厂商分支）。

    每个组件 ``create()`` 成功即登记进 ``resources`` 并统一预热；预热**等到可验证
    的就绪结果**，失败则包成 :class:`PrewarmFailure` 上抛（不得假报就绪）。任一步
    失败由调用方（agent entrypoint）在 ``finally`` 里 ``resources.aclose()`` 逆序释放
    已登记项。仅用于 customize（三槽齐全）；端对端 realtime 由 Java 持有，
    不在 Python 拆成三件套（§6.5 L428）。
    """
    reg = registry if registry is not None else default_registry()
    slots = (("stt", session.stt), ("llm", session.llm), ("tts", session.tts))
    built: dict[str, object] = {}
    for kind, model_config in slots:
        if model_config is None:
            raise UnknownProvider(f"会话快照缺少 {kind} 槽位，无法构建 customize 管线")
        key = reg.key_for(kind, model_config)
        factory = reg.get(*key)
        model_config = model_config.model_copy(update={"adapter": key[2]})
        attr = _AUDIO_SLOT[kind]
        audio = getattr(session.audio, attr) if attr else None  # STT→input、TTS→output、LLM→None
        factory.validate(model_config, audio)  # 只校验能力，不建连接
        component = await factory.create(model_config, resources, audio)
        expected = _EXPECTED_TYPE[kind]
        if not isinstance(component, expected):
            raise ProviderReturnType(
                f"({kind}, {model_config.provider}) 工厂返回 {type(component).__name__}，"
                f"不是 {expected.__name__}"
            )
        # 成功即登记清理（组件 aclose 会关闭其连接池）；随后统一预热
        resources.push_closeable(component, label=":".join(key))
        try:
            await factory.prewarm(component)
        except Exception as exc:  # noqa: BLE001 预热／鉴权失败必须在 prepared 前暴露
            # 预热失败对外的唯一出口：文本既进日志又进 PrewarmFailure 消息，故按 §3.4 L119
            # 统一脱敏（插件把含 token 的原始异常直抛上来也不外泄）；并用 from None 切断
            # __cause__，不让原文顺着 traceback 重现——类型名与详情已存进消息，因果信息不丢
            # （与 parse_control_message 的 raise ... from None 同一做法）。
            logger.error(
                "【管线】(%s, %s, %s) 预热未就绪，不得上报 prepared：%s",
                *key, redact_secrets(exc),
            )
            raise PrewarmFailure(kind, model_config.provider, exc, adapter=key[2]) from None
        built[kind] = component
    return Pipeline(stt=built["stt"], llm=built["llm"], tts=built["tts"])  # type: ignore[arg-type]
