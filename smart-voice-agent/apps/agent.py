"""AI 电话 agent 主程序（LiveKit Agents worker，customize 通道）。

架构（§6.5）：Java owner 是会话权威，Python 只是媒体执行端，绝不自签令牌、不自
执行商业副作用、不在本地做业务检索。

  * 从 dispatch metadata 取 ``sessionId`` ＋ ``bootstrapToken``，连**单一 Nginx WSS**
    控制通道（:mod:`apps.java_channel`）；握手前不连接任何模型（§10.4 L596）；
  * 等 Java 下发 ``session.hello``（含**已校验**的 :class:`SessionConfig` 快照）后，
    才经 :func:`providers.build_pipeline` 按注册键构建 STT／LLM／TTS 三件套，逐通资源
    登记进 :class:`PipelineResources`（成功即登记、失败逆序释放）；
  * 显式 RoomIO（``close_on_disconnect=False``、``delete_room_on_close=False``），
    ``record=False`` 关掉云端自动录制；关闭房间会话／转写广播，仅经 Java 控制通道上报，
    本地保留音频与文本同步（§6.5 L435／L439）；
  * **转人工恢复**：暂停时解除旧的 RoomIO 绑定，``cmd.resume`` 后等本代 SIP 腿进房并绑定，重报
    ``session.media_ready``，Java 据此登记新 peer 身份、冲刷承接话术（§7.1 L455／§7.3 step4-5）；
  * **轮次门控**：``on_user_turn_completed`` 上行 ``turn.user_final`` 并等 Java
    ``turn.decision``——``claimed`` 抛 :class:`StopResponse` 让位、``holding`` 续等、
    ``pass`` 才放行 SDK 生成候选；控制失联一律不放行（不自授权，§6.5 L434）；
  * **响应门控**：系统播报（开场／指令／工具续答）先上行 ``response.created``，等
    ``response.accepted`` 放行（``release``）才真正 ``say``／``generate_reply``，
    ``hold`` 挂起等 ``cmd.playback_gate``，``discard``／未采纳直接丢弃；
  * **LLM 工具桥**：tools schema 由 Java 下发，SDK 触发时以 ``function.call`` 上行、
    等 ``cmd.function_result``（同 callId）回填，Python 不执行 HTTP／SMS 等副作用；
    ``triggerResponse=false`` 时保存结果但抛 ``StopResponse`` 停止本次自动续答（§6.5 L436）；
  * **轮次事件上行**（§6.3 L395）：``stt_node`` 的 ``START_OF_SPEECH``／``END_OF_SPEECH``
    映射为 ``user.speech_started``／``user.speech_stopped``；SDK ``speech_created`` 的完成回调
    按 Java 消费序上报 ``bot.transcript``→``playback.finished``→``response.done``（Java 的
    轮次留档、``responseGenerating`` 复位与 ``afterTurn`` 后置技能全链都依赖这三条）；
  * **轮次 PCM 归档**（§6.4）：``stt_node``／``tts_node`` 逐帧旁路进 :mod:`apps.pcm_archive`，
    按段流式上报二进制帧、段尾排空队列后声明块数／字节数／摘要供 Java 对账；
  * **重连对齐**（§6.3 L404）：``session.resync`` 回放 owner 权威的 FSM／快照／播放状态／命令结果，
    据此收敛 hold 表、把已受理命令计入已处理（不重播 greeting／不重跑工具）；状态无法对齐即终止本代次；
  * 转人工 ``suspend``／``resume``／``close`` 由 Java 命令驱动。

音频采样率一律取**契约声明值**（``RoomOptions.audio_input``／``audio_output``）而非框架默认
24000，使抽头帧、段描述符与 Java 侧留档封装三处天然一致（§6.4 L416）。

已移除生产自治 transcripts 落盘、``post_call_result`` 回调与 Egress 录音（§6.5 L439）；
模型全文日志改为脱敏运维事件。

运行方式：
    python -m apps.agent download-files   # 构建镜像时预下载模型
    python -m apps.agent dev              # 本地调试
    python -m apps.agent start            # 生产模式
"""

from __future__ import annotations

import asyncio
import json
import re
import time
import uuid
from collections.abc import AsyncGenerator, AsyncIterable, Callable
from contextlib import aclosing, suppress
from typing import Any, NamedTuple
from . import config  # 先加载 .env，再导入会读取 HF_ENDPOINT 等环境变量的插件

from livekit import rtc
from livekit.agents import (
    Agent,
    AgentSession,
    ConversationItemAddedEvent,
    JobContext,
    JobProcess,
    ModelSettings,
    RunContext,
    StopResponse,
    WorkerOptions,
    cli,
    function_tool,
    llm,
    stt,
)
from livekit.agents.tokenize.basic import split_words
from livekit.agents.types import USERDATA_TTS_STARTED_TIME
from livekit.agents.voice.events import UserStateChangedEvent
from livekit.agents.voice.io import PlaybackProgressedEvent
from livekit.agents.voice.io import AudioInput
from livekit.agents.voice.room_io import RoomOptions
from livekit.agents.voice.speech_handle import SpeechHandle
from livekit.agents.voice.transcription import TranscriptSynchronizer
from livekit.plugins import silero
from livekit.plugins.turn_detector.multilingual import MultilingualModel

from .call_settings import aec_warmup_seconds, preemptive_options, summary, turn_handling
from .candidate_gate import CandidateGate, CandidateScope
from .common.echo_cancel import EchoCancelledInput, EchoCanceller
from .java_channel import HANDSHAKE_TIMEOUT_S, ChannelClosed, JavaChannel
from .llm.context_composer import compose as compose_context
from .llm.phone_reply import ReplyChunk, stream_phone_reply
from .logging_utils import LatencyAggregator, bind_record_id, logger, redact_secrets, setup_logging, start_loop_watchdog
from .pcm_archive import PcmArchiver
from .playback import ObservedAudioOutput
from .providers import PrewarmFailure, build_pipeline
from .resources import PipelineResources
from .streaming_text import PHONE_TTS_TEXT_TRANSFORMS
from .responses import ResponseScope, ResponseTracker
from .session_contract import FunctionDefinition, SessionConfig
from .audiosocket import SAMPLE_RATE, AudioSocket, CloseReason
from .voxlock_input import VoxLockInput
from .stt import STTFreeQuotaError
from .stt.preflight import (
    PauseObservingVAD, SpeechPause, preflight_transcripts, preserve_equivalent_candidate,
)
from .tts.fixed_speech import ClosingSpeechCache
from .tts.leading_silence import LeadingSilence
from .tts.prepared import PreparedSynthesis, synthesize_prepared

# 命中白名单前先剥掉的标点（NLS 开了标点预测，"好的。"也要能命中）
_PUNCT = "，。！？、,.!? "
# 阿拉伯数字 → 中文读音映射（TTS 逐位拼读，如"123"→"一二三"）
_DIGIT_MAP = str.maketrans("0123456789", "零一二三四五六七八九")
# 回切 AI 后等新 SIP 腿进房的上限（秒）：新腿要等 Java connect() 返回后才由媒体策略 Dial，
# 故须覆盖 SIP 建立时延（略大于部署级 Dial 超时）。超时如实降级——不重绑、不报 media_ready，
# 也绝不强行放行播报（§4 L197「首句仍必须 media_ready，不保留超时后强行播报」）。
RESUME_MEDIA_TIMEOUT_S = 30.0


class _SafeMultilingualModel(MultilingualModel):
    """EOU 推理偶发返回 None 触发插件断言：失败时回退概率 1（视同端点已到达，立即提交）。

    回退 0 会被 SDK 判为“unlikely end”而等满 max endpoint delay（实测 +2.7s），
    破坏回复延迟；VAD 静音已触发端点尝试，推理失败不应再额外等待。
    """

    async def predict_end_of_turn(self, *args, **kwargs):
        try:
            return await super().predict_end_of_turn(*args, **kwargs)
        except Exception:  # noqa: BLE001
            logger.error("【端点】EOU 推理失败，回退概率 1 立即提交端点")
            return 1.0
# 已执行命令集合的容量上限：超出按插入序淘汰最旧——去重只需覆盖「重连窗口内可能重达」的量级，
# 无限增长会让一通长电话的内存随命令数线性膨胀（§6.3 L404）。
_MAX_HANDLED_COMMANDS = 128
_INTERIM_INTERRUPT_MIN_WORDS = 3
_DIRECT_INTERRUPT_PHRASES = frozenset(("停", "停一下", "等一下", "等一等", "等等", "先别说", "请停一下"))
_PHONE_FRAME_MS = 20
# 无固定开场白时给模型的触发语：只传"现在开口"这一个信号，人设与话术风格由 agent 的
# system instructions 承载，不在此重复。用英文是因为它只给模型看、不播给用户。
_GREETING_INSTRUCTION = "Start the call now: speak your opening greeting."


def _normalize(text: str) -> str:
    """将文本转为小写并去掉所有标点符号（白名单命中判定用）。"""
    return re.sub(r"[，。！？、,.!?\s]+", "", text).lower()


def _transliterate_digits(text: str) -> str:
    """把文本里的阿拉伯数字逐位替换为中文读音，供 TTS 播报更自然。"""
    return text.translate(_DIGIT_MAP)


def _new_id(prefix: str) -> str:
    """生成一个符合契约 ``Identifier`` 形状（``^[A-Za-z0-9_.:-]+$``）的关联 ID。"""
    return f"{prefix}-{uuid.uuid4().hex[:16]}"


def _chunk_bytes(chunk: Any) -> int:
    """候选读预算的 ``size_of``：按 UTF-8 字节计量一个 LLM 增量。

    ``llm_node`` 产出 ``ChatChunk | str | FlushSentinel``（后者无 ``model_dump_json``）；
    只对可计量对象计费，哨兵等零字节放行，避免把控制信号误算进 64KiB 预算。
    """
    if isinstance(chunk, str):
        return len(chunk.encode("utf-8"))
    dump = getattr(chunk, "model_dump_json", None)
    if dump is None:
        return 0
    return len(dump().encode("utf-8"))


def _log_task_error(task: "asyncio.Task") -> None:
    """后台任务收尾回调：把未处理异常记为运维事件，避免 fire-and-forget 静默吞错。

    记的是**脱敏后**的 repr：本回调是通用出口，挂上来的任务可能跑到厂商连接边界，
    而 ``repr(InvalidURI(...))`` 会带着 NLS 挂在 query 上的 token（§3.4 L119 把 repr
    与异常原文一并列入凭证禁止进入的形式）。
    """
    if task.cancelled():
        return
    exc = task.exception()
    if exc is not None:
        logger.warning("【后台任务】异常结束：%s", redact_secrets(repr(exc)))


class _Meta(NamedTuple):
    session_id: str
    bootstrap_token: str


def _parse_metadata(raw: Any) -> _Meta:
    """从 dispatch metadata 取 ``sessionId``＋``bootstrapToken``（缺失即失败）。

    只允许受控短时 bootstrap 令牌出现在 metadata（§10.1 L538），模型配置一律经
    ``session.hello`` 下发、不走 metadata。
    """
    data = json.loads(raw) if isinstance(raw, (str, bytes)) else (raw or {})
    session_id = data.get("sessionId") or data.get("session_id") or ""
    token = data.get("bootstrapToken") or data.get("bootstrap_token") or ""
    if not session_id or not token:
        raise ValueError("dispatch metadata 缺少 sessionId／bootstrapToken，拒绝启动")
    return _Meta(str(session_id), str(token))


class _SessionState:
    """本通会话门控状态：generation／snapshot 及当前轮次／响应的关联 ID。

    工具桥与响应门控据此复核候选是否仍有效（generation／snapshot 变化即失效）。
    """

    def __init__(self, snapshot_id: str, generation: int) -> None:
        self.snapshot_id = snapshot_id
        self.generation = generation
        self.req_id: str | None = None
        self.utterance_id: str | None = None
        self.response_id: str | None = None
        self.suspended = False  # 人工期间：不产生 AI 回复、不执行工具
        self.collecting = False  # 收号期间：屏蔽本地 barge-in/预飞/轮次提交（Java cmd.collecting 同步）
        # 候选作用域绑定（§6.5 L434）：input_revision 恒 0（Java 暂未下发修订号，
        # 收到修订语义时升级）；context_version 每次 config_update 递增以作废在途候选。
        self.input_revision = 0
        self.context_version = 0
        # Java 在 response.accepted 里回显的轮次序号（权威）：§6.3 上行的
        # response.done／playback.*／bot.transcript 与 §6.4 段描述符均须携带。
        self.turn_seq = 0
        # §6.4 L417 可恢复上下文的上报状态：ctx_version 是已成功上报的 delta 版本（与 Java
        # 账本同阶）；ctx_reported 记已上报的 itemId——它同时是**恢复幂等**的判据：
        # 复用分支（同一 agent 进程）集合完好，cmd.resume 回放的条目全部跳过；
        # 重派／重建分支是全新进程，集合为空，全量灌入。
        self.responses = ResponseTracker()
        self.ctx_version = 0
        self.ctx_reported: dict[str, None] = {}

    def begin_turn(self, req_id: str, utterance_id: str) -> None:
        self.req_id = req_id
        self.utterance_id = utterance_id
        self.response_id = None


# ---- §6.4 L417-418 可恢复上下文：上报与回灌 ----
# 语义分工：Python 是已确认内容的**权威**（只有它知道是否真播出、结果是否真回填），
# Java 是**账本与回放者**。故每个上报点都落在「确已发生」的时刻，宁少报也不报未确认的。


def _bounded_put(mapping: dict[str, Any], key: str, value: Any, limit: int = _MAX_HANDLED_COMMANDS) -> None:
    """有界登记（插入序淘汰最旧）：长通话下任何按 ID 记账的字典都不得无界增长。"""
    mapping[key] = value
    while len(mapping) > limit:
        del mapping[next(iter(mapping))]


def _ctx_message(role: str, text: str) -> dict[str, Any]:
    """普通对话条目（``kind=message``）。"""
    return {"itemId": _new_id("ctx"), "role": role, "kind": "message", "text": text}


def _ctx_injection(text: str, command_id: str, response_id: str) -> dict[str, Any]:
    """业务注入条目（§6.4 L418）：``kind`` 标记来源并关联 commandId／responseId。

    恢复时按 **assistant** 灌入，**不得**作为新用户转写重复触发附和词拦截与轮次门控。
    """
    return {
        "itemId": _new_id("ctx"), "role": "assistant", "kind": "business_instruction",
        "text": text, "commandId": command_id, "responseId": response_id,
    }


def _ctx_tool_pair(call_id: str, name: str, arguments: dict[str, Any], output: str) -> list[dict[str, Any]]:
    """工具请求与结果**成对**上报（§6.4 L417）：只有结果确实回填才报，
    从源头上排除恢复时重放未完成工具（L417「不重放未完成工具」）。同 ``callId`` 供配对还原。
    """
    return [
        {"itemId": _new_id("ctx"), "role": "assistant", "kind": "function_call", "text": "",
         "callId": call_id, "name": name, "arguments": arguments},
        {"itemId": _new_id("ctx"), "role": "tool", "kind": "function_result", "text": output,
         "callId": call_id, "name": name},
    ]


async def _report_context(channel: JavaChannel, state: _SessionState, items: list[dict[str, Any]]) -> None:
    """把已确认条目上报为一条 ``context.delta``（§6.4 L417）；Java 据此建账并回 ``session.ack``。

    失败只告警、**不推进版本**、不阻断通话：上报失败意味着这批内容无法恢复，
    如实告警远好于假装已入账（§10.5 L609）。已入队但 WS 断导致 Java 未收的情况
    会产生版本缺口，由 Java 账本「如实告警后按实收合并」容错吸收。
    """
    fresh = [it for it in items if it["itemId"] not in state.ctx_reported]
    if not fresh:
        return
    base = state.ctx_version
    try:
        await channel.send(
            "context.delta",
            reqId=state.req_id or _new_id("req"),
            snapshotId=state.snapshot_id,
            baseVersion=base,
            contextVersion=base + 1,
            items=fresh,
        )
    except Exception as exc:  # noqa: BLE001 通道已关／已拆除：本批不入账，如实告警
        logger.warning("【上下文】delta 上报失败（本批未入账）：%s", exc)
        return
    state.ctx_version = base + 1
    for it in fresh:
        _bounded_put(state.ctx_reported, it["itemId"], None)


def _apply_context_item(chat_ctx: Any, item: Any, responses: ResponseTracker) -> None:
    """把一条已确认上下文条目落进 ``ChatContext``（§6.4 L417-418）。

    ``business_instruction`` 一律按 **assistant** 灌入：它是 Java 注入并已播出的内容，
    若按 user 灌入会被当成新用户转写，重复触发附和词拦截与轮次门控（L418 明令禁止）。
    工具请求／结果按 ``callId`` 还原成 SDK 的 ``FunctionCall``／``FunctionCallOutput``，
    令模型看到与首次执行同形状的历史，而不是被压平的一句话。
    """
    kind = item.kind
    if kind == "function_call":
        chat_ctx.insert(llm.FunctionCall(
            call_id=item.callId, name=item.name or "",
            arguments=json.dumps(item.arguments or {}, ensure_ascii=False),
        ))
    elif kind == "function_result":
        chat_ctx.insert(llm.FunctionCallOutput(
            call_id=item.callId, name=item.name or "", output=item.text, is_error=False,
        ))
    else:  # message／business_instruction
        role = item.role if item.role in ("user", "assistant") else "assistant"
        interrupted = role == "assistant" and bool(item.interrupted)
        if interrupted and not item.text:
            return  # 被打断且一个字都没生成：没有可回放的内容，跳过以免灌入空 assistant 发言。
        message = chat_ctx.add_message(role=role, content=item.text, interrupted=interrupted)
        if interrupted and item.generatedText:
            # 新留档的 text 已是全量生成文本；generatedText 只为兼容改造前的旧存档。
            responses.remember_interrupted_text(message.id, item.generatedText)


def _build_bridge_tools(
    channel: JavaChannel, state: _SessionState, tool_defs: tuple[FunctionDefinition, ...]
) -> list[Any]:
    """把 Java 下发的工具 schema 声明为 SDK 原始工具；调用一律桥接回 Java 执行。

    Python **不注册任何可本地执行的业务工具**（§6.5 L436）：SDK 触发时以
    ``function.call`` 上行（携 callId／name／实际 arguments），等 Java 经
    ``cmd.function_result``（同 callId）回填。除 callId 外再复核 generation／snapshot；
    失效候选（人工期间、控制断连）不回填、不触发副作用，``triggerResponse=false``
    时保存结果但停止本次自动续答。
    """
    tools: list[Any] = []
    for tool_def in tool_defs:
        schema = {
            "name": tool_def.name,
            "description": tool_def.description,
            "parameters": tool_def.parameters,
        }

        async def _handler(
            ctx: RunContext, raw_arguments: dict[str, Any], _def: FunctionDefinition = tool_def
        ) -> Any:
            if state.suspended:  # 人工期间不得启动工具
                raise StopResponse()
            response = state.responses.for_handle(ctx.speech_handle)
            if response is None or response.response_id is None:
                raise StopResponse()
            await response.released.wait()
            if (state.suspended or response.generation != state.generation
                    or response.snapshot_id != state.snapshot_id):
                raise StopResponse()
            call_id = ctx.function_call.call_id
            # 冻结发起时的代次／快照：结果返回时据此识别陈旧（resume／config_update 已推进）
            call_generation, call_snapshot = response.generation, response.snapshot_id
            result_fut = channel.expect(("cmd.function_result", "callId", call_id))
            await channel.send(
                "function.call",
                reqId=response.req_id or _new_id("req"),
                utteranceId=response.utterance_id or _new_id("utt"),
                responseId=response.response_id,
                snapshotId=call_snapshot,
                callId=call_id,
                name=_def.name,
                # 仅日志使用脱敏摘要，实际 arguments 原样上行交 Java 校验授权
                arguments=raw_arguments,
            )
            logger.info("【工具】上行 function.call name=%s callId=%s", _def.name, call_id)
            try:
                result = await result_fut
            except ChannelClosed:
                logger.warning("【工具】控制失联，放弃回填 callId=%s", call_id)
                raise StopResponse()
            # 结果返回时复核：人工接管（suspend）或代次／快照已变（resume／config_update）后
            # 到达的陈旧结果不得回填——否则会把旧代次工具输出注入新模型（§10.3 L580、L566）。
            if (
                result is None
                or state.suspended
                or state.generation != call_generation
                or state.snapshot_id != call_snapshot
            ):
                logger.warning(
                    "【工具】结果已失效不回填 callId=%s suspended=%s gen(%s→%s) snapshot(%s→%s)",
                    call_id, state.suspended, call_generation, state.generation,
                    call_snapshot, state.snapshot_id,
                )
                raise StopResponse()
            # §6.4 L417-418：结果确已回填，把「工具请求＋结果」成对入账（恢复时按 callId 配对，
            # 不重跑检索）；triggerResponse=false 只停本次自动续答，结果同样已确认，故在分支之前统一上报。
            await _report_context(
                channel, state,
                _ctx_tool_pair(call_id, _def.name, raw_arguments, result.output),
            )
            if not result.triggerResponse:
                # 保存匹配工具结果但停止本次自动续答（§6.5 L436）
                raise StopResponse()
            return result.output

        tools.append(function_tool(raw_schema=schema)(_handler))
    return tools


class SmartCallAgent(Agent):
    """电话客服 agent：默认管线 + 附和词白名单过滤 + 数字转写 + AEC + 轮次门控。"""

    def __init__(self, *, session_cfg: SessionConfig, channel: JavaChannel, state: _SessionState,
                 speech_pause: SpeechPause | None = None) -> None:
        rt = session_cfg.runtime
        super().__init__(
            instructions=session_cfg.instructions,
            tools=_build_bridge_tools(channel, state, session_cfg.tools),
            allow_interruptions=rt.interruption.enabled,
        )
        self._cfg = session_cfg
        self._channel = channel
        self._state = state
        # 预飞抢跑开关的载体：为 None 即关闭，stt_node 不包事件流、不改写候选比对基准。
        # 非 None 时由 entrypoint 里的 PauseObservingVAD 喂 VAD 停顿事件。
        self._speech_pause = speech_pause
        # LLM 首段文本可能晚于两秒到达；预建会话与候选共用有效期，避免提前回收后再付建连延迟。
        self._prepared_synthesis = PreparedSynthesis(
            ttl_seconds=rt.preemptive.candidate_ttl_ms / 1000.0,
        )
        self._backchannels = {_normalize(w) for w in rt.text_processing.backchannel_words}
        self._transliterate = rt.text_processing.transliterate_numbers
        # 回声消除器（可选）：一通电话一个实例，随 Agent 创建／销毁。
        self._aec = (
            EchoCanceller(
                stream_delay_ms=rt.aec.delay_ms,
                noise_suppression=rt.aec.noise_suppression,
                high_pass_filter=rt.aec.high_pass,
            )
            if rt.aec.enabled
            else None
        )
        # 候选读预算（§6.5 L434）：Java 授权前，llm_node 交给 SDK 的增量至多
        # max_unaccepted_bytes，超出即暂停等 response.accepted；candidate_ttl_ms 内未
        # 采纳则作废。契约区间与 CandidateGate 校验逐字对齐，直接透传不再发明默认。
        self._session_id = channel.session_id
        self._cand_ttl_ms = rt.preemptive.candidate_ttl_ms
        self._cand_max_bytes = rt.preemptive.max_unaccepted_bytes
        self._gate: CandidateGate | None = None
        self._gate_scope: CandidateScope | None = None
        # 本轮用户回复的响应身份；系统播报按 SpeechHandle 单独绑定。
        self._pending_response: ResponseScope | None = None
        # §6.4 轮次 PCM 归档：user／bot 两个方向各自成段流式上报 Java 留档。
        # 采样率取契约声明值（而非房间实际值）：归档段内部按需重采样归一，使 Java 侧
        # 按契约采样率封装 WAV 不会变速（§6.4 L416）。
        self._archiver = PcmArchiver(
            channel,
            state,
            user_rate=session_cfg.audio.input.sampleRate,
            bot_rate=session_cfg.audio.output.sampleRate,
        )
        # 早期 utteranceId：段描述符要求 user 方向必须携 utteranceId，而正式 ID 到
        # on_user_turn_completed 才生成；故开口时先预分配，轮次收尾时原样沿用（两边一致）。
        self._pending_utt: str | None = None
        # 正在后台收尾的 user 归档段（flush＋audio.end）：轮次收尾时 await 它，保证
        # audio.end 先于 turn.user_final 到达 Java（同为控制帧、FIFO 保序）。
        self._user_closing: asyncio.Task | None = None
        self._last_final_transcript_at: float | None = None
        self._user_speech_started_at: float | None = None
        self._interruption_speech: SpeechHandle | None = None
        self._closing_cache = (ClosingSpeechCache(session_cfg.tts, transliterate=self._transliterate,
                                                  secret=config.LIVEKIT_API_SECRET)
                               if session_cfg.tts is not None else None)

    def _take_utterance(self) -> str:
        """取本轮 utteranceId：首次调用预分配并缓存，同一轮内后续调用返回同一个。"""
        if self._pending_utt is None:
            self._pending_utt = _new_id("utt")
        return self._pending_utt

    def _on_user_state_changed(self, event: UserStateChangedEvent) -> None:
        if event.new_state != "speaking":
            if event.old_state == "speaking":
                logger.info("【耗时】SDK 语音结束 offset_at=%.6f", event.created_at)
            return
        # LiveKit backdates created_at to the estimated onset. Use monotonic time for subsequent deltas.
        self._user_speech_started_at = time.perf_counter() - max(0, time.time() - event.created_at)
        handle = self.session.current_speech
        # Speech may still be generating when the caller starts a new utterance.
        # Bind that onset too, so its final transcript is not mistaken for echo
        # when the first playback frame arrives before recognition completes.
        self._interruption_speech = (
            handle if handle is not None and not handle.interrupted and not handle.done() else None
        )
        logger.info("【耗时】VAD 开口 onset=%.6f speech_id=%s", event.created_at,
                    self._interruption_speech.id if self._interruption_speech else None)

    def _playing_speech(self) -> SpeechHandle | None:
        handle = self.session.current_speech
        scope = self._state.responses.for_handle(handle)
        # LiveKit 暂停待确认的播报时，agent_state 已切回 listening。
        if (handle is not None and scope is not None and scope.playback_started
                and not handle.interrupted and not handle.done()):
            return handle
        return None

    def _maybe_confirm_interruption(self, handle: SpeechHandle, text: str, *, final: bool = False) -> None:
        options = self._cfg.runtime.interruption
        started_at = self._user_speech_started_at
        if (self._state.suspended or (self.session.user_state != "speaking" and not final)
                or not options.enabled or not handle.allow_interruptions
                or started_at is None or handle is not self._interruption_speech):
            return
        elapsed_ms = (time.perf_counter() - started_at) * 1000
        normalized = _normalize(text)
        direct = normalized in _DIRECT_INTERRUPT_PHRASES and (len(normalized) > 1 or final)
        if not direct:
            if final or elapsed_ms < options.min_duration_ms:
                return
            words = split_words(text, split_character=True)
            if len(words) < max(options.min_words, _INTERIM_INTERRUPT_MIN_WORDS):
                return
        handle.interrupt(source="user_turn")
        logger.info("【打断】%s转写确认插话 VAD语音起点→确认=%.0fms speech_id=%s",
                    "最终" if final else "中间", elapsed_ms, handle.id)

    def _observe_playback(self, event: str, event_at: float | None = None) -> None:
        if self._aec is not None:
            if event == "pause":
                self._aec.pause_render()
            elif event == "resume":
                self._aec.resume_render()
            elif event == "clear_requested":
                self._aec.clear_render()
        handle = self.session.current_speech
        scope = self._state.responses.for_handle(handle)
        elapsed_ms = None
        if self._user_speech_started_at is not None and handle is self._interruption_speech:
            elapsed_ms = round((time.perf_counter() - self._user_speech_started_at) * 1000, 1)
        logger.info("【播放】%s speech_id=%s responseId=%s at=%.6f since_vad_onset_ms=%s",
                    event, handle.id if handle else None, scope.response_id if scope else None,
                    event_at if event_at is not None else time.time(), elapsed_ms)

    def _observe_playback_progress(self, event: PlaybackProgressedEvent) -> None:
        handle = self.session.current_speech
        scope = self._state.responses.for_handle(handle)
        logger.debug("【播放】local_playout_progress speech_id=%s responseId=%s start=%.6f end=%.6f offset_ms=%.1f",
                     handle.id if handle else None, scope.response_id if scope else None,
                     event.started_at, event.started_at + event.duration, event.offset * 1000)

    # ---- 候选读预算门控（llm_node 侧；复用 stage-0 已测的 CandidateGate）----
    def _new_scope(self, attempt_id: str) -> CandidateScope:
        """以当前会话状态绑定候选作用域；generation／snapshot／context 变化即令旧候选失效。"""
        response = self._state.responses.current()
        utterance_id = (response.utterance_id or self._take_utterance()) if response else self._state.utterance_id
        return CandidateScope(
            session_id=self._session_id,
            generation=self._state.generation,
            snapshot_id=self._state.snapshot_id,
            utterance_id=utterance_id or _new_id("utt"),
            input_revision=self._state.input_revision,
            context_version=self._state.context_version,
            attempt_id=attempt_id,
        )

    def _supersede_gate(self) -> None:
        """新推测尝试前作废上一个未采纳候选（抢占式重试：后一尝试取代前一）。"""
        if self._gate is not None:
            self._gate.cancel("superseded")
        self._gate = None
        self._gate_scope = None

    def _begin_candidate_gate(self) -> CandidateGate:
        """为本次回复创建读取预算，重试也使用同一个门。"""
        self._supersede_gate()
        scope = self._new_scope(_new_id("attempt"))
        gate = CandidateGate(scope, ttl_ms=self._cand_ttl_ms, max_bytes=self._cand_max_bytes)
        self._gate, self._gate_scope = gate, scope
        return gate

    def accept_current_gate(self, response_id: str) -> bool:
        """``response.accepted(release)`` 到达：放行当前候选读预算（作用域自校、幂等）。"""
        if self._gate is None or self._gate_scope is None:
            return False
        return self._gate.accept(self._gate_scope, response_id)

    def _invalidate_gate(self, reason: str) -> None:
        """接管／挂起／终结／代次或快照变化／控制失联：立即作废在途候选，不等读满。"""
        if self._gate is not None:
            self._gate.cancel(reason)
        self._gate = None
        self._gate_scope = None
        self._state.responses.invalidate()
        self._pending_response = None
        self._prepared_synthesis.discard_pending()

    async def llm_node(
        self, chat_ctx: llm.ChatContext, tools: list[llm.Tool], model_settings: ModelSettings
    ) -> AsyncIterable[ReplyChunk]:
        """重写 LLM 节点：默认产出的增量流经候选读预算门控后再交给 SDK（§6.5 L434）。

        身份取自本节点的 SpeechHandle；已授权的响应建门即放行，推测候选按预算
        读取。TTS 首帧另外等待本响应的 response.accepted(release)。
        """
        response = self._state.responses.enter_llm(chat_ctx)
        handle = self._state.responses.current_handle()
        if response and (response.snapshot_id != self._state.snapshot_id
                         or response.generation != self._state.generation):
            raise asyncio.CancelledError("stale_response")
        if response is not None:
            response.generated_text = None
        if (handle is not None and self.session.output.audio_enabled and self.session.output.audio is not None
                and self._cfg.runtime.preemptive.preemptive_tts):
            self._prepared_synthesis.prepare(
                handle, self._get_activity_or_raise().tts, self.session.conn_options.tts_conn_options,
            )
        started_at = time.perf_counter()
        first_text = True
        generated_parts: list[str] = []
        gate = self._begin_candidate_gate()
        if response is not None:
            response.gate = gate
            if response.released.is_set():
                self.accept_current_gate(response.response_id)
        stream = stream_phone_reply(
            lambda context: gate.stream(Agent.default.llm_node(self, context, tools, model_settings), _chunk_bytes),
            # 发给模型前过一道历史护栏；SDK 与 Java 留档用的仍是未裁剪的 chat_ctx。
            # full_text 把被打断截断的 assistant 发言换回完整生成文本，模型才不会
            # 照着"自己说了半句就停"的范例继续输出碎片。
            compose_context(chat_ctx, full_text=self._state.responses.full_text_for)[0],
        )
        async with aclosing(stream):
            async for chunk in stream:
                content = chunk if isinstance(chunk, str) else (
                    chunk.delta.content if isinstance(chunk, llm.ChatChunk) and chunk.delta else None
                )
                if first_text and content:
                    first_text = False
                    logger.info("【耗时】LLM 首段正文到达：%.0fms speech_id=%s requestId=%s",
                                (time.perf_counter() - started_at) * 1000,
                                response.handle_id if response else "unknown",
                                chunk.id if isinstance(chunk, llm.ChatChunk) else None)
                if response is not None and content:
                    # 边收边存：被打断时 SDK 会取消本生成器，流末尾的赋值永远走不到，
                    # 而那一刻已生成的全文正是下一轮历史该看见的内容。
                    generated_parts.append(content)
                    response.generated_text = "".join(generated_parts)
                yield chunk

    async def on_user_turn_completed(self, turn_ctx: llm.ChatContext, new_message: llm.ChatMessage) -> None:
        """轮次门控：上行用户最终文本，等 Java ``turn.decision`` 决定是否放行本轮回复。

        ``claimed``（Java 接管，如 KB 命中／转接）抛 :class:`StopResponse` 让位；
        ``holding`` 续等后续裁决；``pass`` 返回后 SDK 才按最终文本／上下文／tools 生成
        候选。控制失联一律不放行——绝不因本地等待超时自行授权（§6.5 L434）。
        """
        committed_at = time.perf_counter()
        final_transcript_at, self._last_final_transcript_at = self._last_final_transcript_at, None
        if self._state.suspended:  # 人工期间不产生 AI 回复
            self._invalidate_gate("suspended")
            raise StopResponse()
        text = new_message.text_content or ""
        # §6.4：先确保本轮 user 归档段已收尾（audio.end 已入队），再上行 turn.user_final。
        # 两者同为控制帧、FIFO 保序；若顺序颠倒，Java 留档时 audio.end 尚未到达，会把
        # 一段完整音频误判为缺口。收尾任务在 END_OF_SPEECH 时已后台启动（与 SDK 的端点
        # 判定耗时重叠），此处 await 通常立即返回；归档异常绝不得阻断轮次。
        closing, self._user_closing = self._user_closing, None
        if closing is not None:
            try:
                await closing
            except Exception as exc:  # noqa: BLE001 归档失败只留缺口，不拖垮对话
                logger.warning("【归档】user 段收尾异常，本轮留档可能不完整：%s", exc)
        await self._archiver.close_user()  # 兜底：未收到 END_OF_SPEECH（文本输入等）时段仍开着
        req_id, utt_id = _new_id("req"), self._take_utterance()
        if final_transcript_at is not None:
            logger.info("【耗时】最终转写→端点提交：%.0fms reqId=%s（不含ASR转写）",
                        (committed_at - final_transcript_at) * 1000, req_id)
        self._pending_utt = None  # 本轮已定型，下一轮开口重新预分配
        self._state.begin_turn(req_id, utt_id)
        # 先登记等待再上行，避免 decision 早于 expect 注册到达而丢失
        decision_fut = self._channel.expect(("turn.decision", "reqId", req_id))
        await self._channel.send(
            "turn.user_final",
            reqId=req_id,
            utteranceId=utt_id,
            snapshotId=self._state.snapshot_id,
            inputRevision=self._state.input_revision,
            text=text,
        )
        # §6.4 L417：用户最终文本一旦上行即已确认，立即入账（claimed 也算——用户确实说了这句，
        # 恢复时 AI 必须看见它，否则回切后对话缺一轮）。
        if text:
            await _report_context(self._channel, self._state, [_ctx_message("user", text)])
        try:
            decision = await decision_fut
        except ChannelClosed:
            logger.warning("【轮次】控制失联，本轮不放行 reqId=%s", req_id)
            self._invalidate_gate("control_disconnected")
            raise StopResponse()
        if decision.decision == "claimed":
            logger.info("【轮次】Java 接管本轮（claimed），让位不回复 reqId=%s", req_id)
            # 预飞/抢跑候选可能已在播：StopResponse 只放弃本轮回复、不打断在播音频，
            # 须强制打断，否则用户听到的是抢跑答复而非业务指令答复
            self.session.interrupt(force=True)
            self._state.responses.cancel_candidate("claimed")
            raise StopResponse()
        logger.info("【轮次】Java 放行（pass），生成候选 reqId=%s len=%d", req_id, len(text))
        # pass 后才授权本次反应式回复的输出：上行 response.created，等 response.accepted
        # 放行候选读预算（不阻塞本协程返回，SDK 得以采纳/续生成候选）。
        self._pending_response = self._state.responses.prepare_user(
            new_message, snapshot_id=self._state.snapshot_id, generation=self._state.generation,
            response_id=_new_id("resp"), req_id=req_id, utterance_id=utt_id,
        )
        self._pending_response.final_transcript_at = final_transcript_at
        self._state.response_id = self._pending_response.response_id
        self._spawn_gate_response(req_id, utt_id)

    def _spawn_gate_response(self, req_id: str, utt_id: str) -> None:
        """后台跑反应式响应门控；控制失联时其 expect 会被 aclose 失败，任务自行收尾。"""
        task = asyncio.ensure_future(self._gate_reactive_response(req_id, utt_id, self._pending_response))
        task.add_done_callback(_log_task_error)

    async def _gate_reactive_response(self, req_id: str, utt_id: str, response: ResponseScope | None) -> None:
        """反应式回复的 ``response.created`` → ``response.accepted`` 输出门控（§6.5 L434）。

        ``hold`` 暂停播放和工具执行，等 Java 知识库检索完成后放行或丢弃。
        """
        if response is None:
            return
        resp_id = response.response_id
        attempt_id = response.gate.scope.attempt_id if response.gate else _new_id("attempt")
        accepted_fut = self._channel.expect(("response.accepted", "responseId", resp_id))
        playback_fut = self._channel.expect(("cmd.playback_gate", "responseId", resp_id))
        try:
            await self._channel.send(
                "response.created", reqId=req_id, responseId=resp_id, utteranceId=utt_id,
                snapshotId=response.snapshot_id, system=False, attemptId=attempt_id,
            )
            accepted = await accepted_fut
            response.turn_seq = accepted.turnSeq
            self._state.turn_seq = accepted.turnSeq
            gate = accepted.gate
            if gate == "hold":
                # 允许后台生成/合成；首帧与工具仍必须等待 released。
                if response.gate is not None:
                    response.gate.accept(response.gate.scope, resp_id)
                gate = (await playback_fut).gate
            if (self._pending_response is response and not response.settled.is_set()
                    and not self._state.suspended and response.generation == self._state.generation
                    and response.snapshot_id == self._state.snapshot_id and accepted.accepted and gate == "release"):
                response.released.set()
                if response.gate is not None:
                    response.gate.accept(response.gate.scope, resp_id)
            else:
                self._state.responses.cancel_response(response, "response_not_released")
                if accepted.accepted:
                    await self._channel.send("response.done", responseId=resp_id, snapshotId=response.snapshot_id,
                                             turnSeq=response.turn_seq, status="interrupted")
        except ChannelClosed:
            logger.warning("【响应】控制失联，作废反应式候选 responseId=%s", resp_id)
            self._state.responses.cancel_response(response, "control_disconnected")
        finally:
            accepted_fut.cancel()
            if playback_fut.done() and not playback_fut.cancelled():
                playback_fut.exception()
            playback_fut.cancel()
            response.settled.set()

    async def _log_stt_events(
        self, events: AsyncGenerator[stt.SpeechEvent, None],
    ) -> AsyncGenerator[stt.SpeechEvent, None]:
        """在预生成和声纹门控之前记录各适配器交付的识别事件。"""
        kinds = stt.SpeechEventType
        last_interim = None
        async with aclosing(events):
            async for event in events:
                if event.type == kinds.START_OF_SPEECH:
                    last_interim = None
                elif event.type in (kinds.INTERIM_TRANSCRIPT, kinds.FINAL_TRANSCRIPT):
                    final = event.type == kinds.FINAL_TRANSCRIPT
                    data = event.alternatives[0] if event.alternatives else None
                    info = (data.metadata or {}) if data is not None else {}
                    key = (info.get("task_id", event.request_id), info.get("sentence_id"))
                    if final or (data is not None and data.text and key != last_interim):
                        handle = self.session.current_speech
                        logger.info("【ASR】%s task=%s sentence=%s begin_ms=%s end_ms=%s "
                                    "stream_offset_ms=%s chars=%d speech_id=%s",
                                    "最终转写" if final else "首个中间转写", *key,
                                    info.get("audio_start_ms"), info.get("audio_end_ms"),
                                    info.get("stream_offset_ms"), len(data.text) if data is not None else 0,
                                    handle.id if handle is not None else None)
                        last_interim = None if final else key
                yield event

    async def stt_node(
        self, audio: AsyncIterable[rtc.AudioFrame], model_settings: ModelSettings
    ) -> AsyncIterable[stt.SpeechEvent]:
        """重写 STT 节点：AI 播报期间命中白名单的附和词不打断、不回复。

        白名单只在"AI 正在说话"时拦截，避免把附和词当成打断；AI 空闲时用户说的
        "好的／嗯"是正常回答，照常放行触发回复。日志脱敏（不回显识别全文）。

        本节点同时是 §6.3／§6.4 的 **user 侧接缝**：逐帧旁路进归档（:meth:`_user_tap`），
        并把 ``START_OF_SPEECH``／``END_OF_SPEECH`` 映射为上行 ``user.speech_started``／
        ``user.speech_stopped``——Java 据此维护 ``userSpeaking`` 和静默引导计时。
        """
        # AEC runs on session.input.audio, before the SDK splits audio for VAD and STT.
        generation = self._state.generation
        audio_in = self._user_tap(audio)
        try:
            events = self._log_stt_events(Agent.default.stt_node(self, audio_in, model_settings))
            if self._speech_pause is not None:
                # 把稳定下来的 partial 升级成 PREFLIGHT_TRANSCRIPT，交给 SDK 原生抢先生成。
                # 稳定窗、最少词数与句尾白名单门槛都是 preflight.py 顶部的常量。
                events = preflight_transcripts(events, pause=self._speech_pause)
            async with aclosing(events):
                async for ev in events:
                    if self._state.suspended or generation != self._state.generation:
                        continue
                    if self._state.collecting:
                        # 收号期间用户语音不进入 STT 下游：不打断收号播报、不预飞、不提交轮次
                        continue
                    if ev.type == stt.SpeechEventType.START_OF_SPEECH:
                        await self._on_speech_started()
                    elif ev.type == stt.SpeechEventType.END_OF_SPEECH:
                        await self._on_speech_stopped()
                    elif ev.type in (stt.SpeechEventType.INTERIM_TRANSCRIPT, stt.SpeechEventType.PREFLIGHT_TRANSCRIPT,
                                     stt.SpeechEventType.FINAL_TRANSCRIPT):
                        text = ev.alternatives[0].text if ev.alternatives else ""
                        if self._state.suspended or generation != self._state.generation:
                            continue
                        playing = self._playing_speech()
                        # The SDK treats every final ASR result as an interruption,
                        # even if VAD never detected speech. During AEC-protected
                        # playback, residual echo can produce those short results.
                        # Require a VAD onset belonging to this playback before
                        # passing them to the SDK; idle-turn recognition is unchanged.
                        if (self._aec is not None and playing is not None
                                and self._interruption_speech is not playing):
                            if ev.type == stt.SpeechEventType.FINAL_TRANSCRIPT:
                                logger.info("【打断过滤】播放中无对应 VAD 开口，忽略残余转写 len=%d", len(text))
                            continue
                        if playing is not None and _normalize(text) in self._backchannels:
                            if ev.type == stt.SpeechEventType.FINAL_TRANSCRIPT:
                                # 静默写入历史：不打断、不触发回复，但对话记录完整
                                chat_ctx = self.chat_ctx.copy()
                                chat_ctx.add_message(role="user", content=text)
                                await self.update_chat_ctx(chat_ctx)
                                logger.info("【打断过滤】AI 播报中命中附和词，已记录不打断（len=%d）", len(text))
                            continue
                        if ev.type == stt.SpeechEventType.PREFLIGHT_TRANSCRIPT:
                            # Only idle turns should start a speculative reply from partial speech.
                            if playing is not None or self._state.suspended or not self._cfg.runtime.preemptive.enabled:
                                continue
                        elif playing is not None:
                            self._maybe_confirm_interruption(
                                playing, text, final=ev.type == stt.SpeechEventType.FINAL_TRANSCRIPT,
                            )
                        if ev.type == stt.SpeechEventType.FINAL_TRANSCRIPT and text:
                            self._last_final_transcript_at = time.perf_counter()
                            if self._speech_pause is not None:
                                # 必须赶在 yield 之前：只差句末标点时改写 SDK 的候选比对基准，
                                # 让抢跑候选活下来；正文真不一致仍由本函数内部作废。
                                preserve_equivalent_candidate(self._get_activity_or_raise(), text)
                    yield ev
        except STTFreeQuotaError as exc:
            # 识别节点正常退出，避免 SDK 在本次通话内重建已被额度拒绝的流。
            logger.error("【语音】ASR 免费额度耗尽，请检查模型用量及计费设置：%s", exc)
            session = self.session
            try:
                await self._channel.send("session.error", reasonCode="stt_free_quota_exhausted")
                await self._channel.flush()
            except ChannelClosed:
                logger.warning("【语音】控制通道已关闭，无法上报 ASR 免费额度错误")
            finally:
                session.shutdown(drain=False)

    async def _user_tap(self, audio: AsyncIterable[rtc.AudioFrame]) -> AsyncIterable[rtc.AudioFrame]:
        """user 侧 PCM 抽头（§6.4）：逐帧旁路进归档，原帧照旧交给 STT。

        抽头点在 **AEC 之后**：留档要的是消完回声的干净音频，否则录音里混着 AI 自己的声音。
        归档异常绝不影响识别链路——留档缺一段可以如实标记缺口，用户说的话听不清不行。
        """
        async for frame in audio:
            try:
                await self._archiver.feed_user(frame)
            except Exception as exc:  # noqa: BLE001 归档不得拖垮通话
                logger.warning("【归档】user 帧旁路失败（跳过本帧）：%s", exc)
            yield frame

    async def _on_speech_started(self) -> None:
        """用户开口：开归档段（回补预卷句首）并上行 ``user.speech_started``（§6.3 L395）。"""
        utt_id = self._take_utterance()
        try:
            await self._archiver.begin_user(utt_id)
            await self._channel.send("user.speech_started", utteranceId=utt_id)
        except Exception as exc:  # noqa: BLE001 上行失败不得中断识别（Java 侧 idle 策略另有心跳兜底）
            logger.warning("【语音】speech_started 上报失败：%s", exc)

    async def _on_speech_stopped(self) -> None:
        """用户停顿：上行 ``user.speech_stopped``，并**后台**启动归档段收尾。

        收尾（flush＋audio.end）放到后台任务，与 SDK 从 END_OF_SPEECH 到轮次完成的端点
        判定耗时重叠；:meth:`on_user_turn_completed` 再 await 它，既不给识别链路加延迟，
        又保证 audio.end 先于 turn.user_final 到达 Java。
        """
        try:
            await self._channel.send(
                "user.speech_stopped",
                utteranceId=self._pending_utt or self._state.utterance_id or _new_id("utt"),
            )
        except Exception as exc:  # noqa: BLE001
            logger.warning("【语音】speech_stopped 上报失败：%s", exc)
        task = asyncio.ensure_future(self._archiver.close_user())
        task.add_done_callback(_log_task_error)
        self._user_closing = task

    async def tts_node(
        self, text: AsyncIterable[str], model_settings: ModelSettings
    ) -> AsyncIterable[rtc.AudioFrame]:
        """重写 TTS 节点：可选把阿拉伯数字逐位转中文读音；开 AEC 时喂参考路。

        AEC render 输入取**实际放行的输出帧**（§6.5 L437）——门控在响应层完成，未
        采纳的候选不会进入本节点，故此处逐帧 push_render 即真实播出音频。

        本节点同时是 §6.3／§6.4 的 **bot 侧接缝**：首帧开归档段并上行 ``playback.started``、
        逐帧旁路进归档。完成文本由 _on_speech_done 从 SpeechHandle.chat_items 获取，
        避免把提前合成但未播放的文本入账。
        """
        src = text
        if self._transliterate:

            async def _mapped() -> AsyncIterable[str]:
                async for chunk in text:
                    yield _transliterate_digits(chunk)

            src = _mapped()

        response = self._state.responses.current()
        if response is None:
            raise RuntimeError("tts_without_speech_scope")
        def synthesize():
            prepared = self._prepared_synthesis.take(
                self._state.responses.current_handle(), self._get_activity_or_raise().tts,
            )
            return synthesize_prepared(prepared, src) if prepared else Agent.default.tts_node(self, src, model_settings)

        trimmer = LeadingSilence()
        voiced_at = None
        voiced_before_release = False

        async def playback_frames():
            nonlocal voiced_at, voiced_before_release
            frames = (self._closing_cache.stream(response.closing_text, src, synthesize)
                      if self._closing_cache is not None and response.closing_text is not None else synthesize())
            first = True
            async with aclosing(frames):
                async for frame in frames:
                    if first:
                        first = False
                        synthesis_started_at = frame.userdata.get(USERDATA_TTS_STARTED_TIME)
                        if synthesis_started_at is not None:
                            logger.info("【耗时】TTS 首帧到达 %.1fms speech_id=%s",
                                        (time.perf_counter() - synthesis_started_at) * 1000, response.handle_id)
                    playable_frames = trimmer.push(frame)
                    first_voiced = voiced_at is None and trimmer.speech_detected
                    if first_voiced:
                        voiced_at = time.perf_counter()
                        voiced_before_release = not response.released.is_set()
                        logger.info("【耗时】TTS 首段有声音频就绪 released=%s speech_id=%s",
                                    not voiced_before_release, response.handle_id)
                    for index, playable in enumerate(playable_frames):
                        yield playable, first_voiced and index == len(playable_frames) - 1
            for playable in trimmer.finish():
                yield playable, False

        started = False
        async with aclosing(playback_frames()) as frames:
            async for frame, first_voiced in frames:
                if not started:
                    started = True
                    first_frame_at = time.perf_counter()
                    if trimmer.trimmed_ms > 0:
                        logger.info("【耗时】TTS 前导静音裁剪 %.0fms speech_id=%s",
                                    trimmer.trimmed_ms, response.handle_id)
                    await response.released.wait()
                    if (self._state.suspended or response.generation != self._state.generation
                            or response.snapshot_id != self._state.snapshot_id):
                        raise asyncio.CancelledError("stale_response")
                    if response.final_transcript_at is not None:
                        logger.info("【耗时】最终转写→首帧放行：%.0fms responseId=%s speech_id=%s（不含ASR转写及电话下行）",
                                    (time.perf_counter() - response.final_transcript_at) * 1000,
                                    response.response_id, response.handle_id)
                    logger.info("【耗时】TTS首帧等待播放授权 %.1fms responseId=%s speech_id=%s",
                                (time.perf_counter() - first_frame_at) * 1000,
                                response.response_id, response.handle_id)
                    await self._on_playback_started(response.response_id, response)
                try:
                    await self._archiver.feed_bot(frame, response.response_id)
                except Exception as exc:  # noqa: BLE001 归档绝不得阻断真实播报
                    logger.warning("【归档】bot 帧旁路失败（跳过本帧）：%s", exc)
                if first_voiced and voiced_at is not None:
                    logger.info("【耗时】TTS 首段有声音频进入播放流 提前就绪=%s 就绪→输出=%.1fms speech_id=%s",
                                voiced_before_release, (time.perf_counter() - voiced_at) * 1000,
                                response.handle_id)
                yield frame
        # 段收尾必须早于 playback.finished／response.done：Java 收到 playback.finished 即
        # drain 归档，audio.end 迟到会让对账在 drain 之后才完成，缺口标记读不到。
        try:
            if started and response.response_id is not None:
                await self._archiver.close_bot(response.response_id)
        except Exception as exc:  # noqa: BLE001
            logger.warning("【归档】bot 段收尾异常，本轮留档可能不完整：%s", exc)

    async def _on_playback_started(self, resp_id: str, response: ResponseScope | None = None) -> None:
        """首帧到达：开 bot 归档段并上行 ``playback.started``（§6.3 L395）。"""
        if response is not None:
            response.playback_started = True
        turn_seq = response.turn_seq if response else self._state.turn_seq
        snapshot_id = response.snapshot_id if response else self._state.snapshot_id
        try:
            await self._archiver.begin_bot(resp_id, turn_seq=turn_seq)
            await self._channel.send(
                "playback.started",
                responseId=resp_id,
                snapshotId=snapshot_id,
                turnSeq=turn_seq,
                status="completed",
            )
        except Exception as exc:  # noqa: BLE001 上行失败不得中断播报
            logger.warning("【播报】playback.started 上报失败：%s", exc)


class _CallController:
    """把 Java 下行命令映射到 :class:`AgentSession` 动作，并实施响应门控。

    下行 handler 由 :meth:`JavaChannel._on_text` **同步**回调，故需 await 的门控操作
    一律 ``_spawn`` 成后台任务（在 :meth:`aclose` 统一取消）。
    """

    def __init__(
        self, *, channel: JavaChannel, session_cfg: SessionConfig, session: AgentSession,
        agent: SmartCallAgent, state: _SessionState, media: AudioSocket, room: rtc.Room,
    ) -> None:
        self._ch = channel
        self._cfg = session_cfg
        self._session = session
        self._agent = agent
        self._state = state
        self._tasks: set[asyncio.Task] = set()
        self._media = media
        self._room = room
        self._suspend_task: asyncio.Task | None = None
        self._last_suspend_id: str | None = None
        self._held: dict[str, Any] = {}  # responseId → 挂起（hold）的播报闭包
        # 已执行命令（有界，插入序淘汰最旧）：重连 resync 回放命令结果时预填，令重复到达的
        # cmd.speak_*／cmd.config_update 不再产生第二次副作用（§6.3 L404「不重播 greeting、不重跑工具」）。
        self._handled: dict[str, None] = {}
        # §6.4 L418 业务注入登记（responseId → commandId，有界）：系统播报收尾时据此把已播出的
        # 文本标为 business_instruction，恢复时按 assistant 灌入而不被当成新用户转写。
        self._injections: dict[str, str] = {}

    def register(self) -> None:
        # 有可听／可观察副作用的命令经 _dedup 包装：同一 commandId 只执行一次（§6.3 L404）。
        # 生命周期命令（suspend／resume／close）与幂等命令（cancel_response／playback_gate）**不**包装——
        # 恢复期重绑可能先于 cmd.resume 到达，把 resume 去重掉会让 agent 永久停在暂停态。
        self._ch.on("cmd.start_conversation", self._dedup(self._on_start_conversation))
        self._ch.on("cmd.speak_text", self._dedup(self._on_speak_text))
        self._ch.on("cmd.speak_instruction", self._dedup(self._on_speak_instruction))
        self._ch.on("cmd.cancel_response", self._on_cancel)
        self._ch.on("cmd.collecting", self._on_collecting)
        self._ch.on("cmd.playback_gate", self._on_playback_gate)
        self._ch.on("cmd.config_update", self._dedup(self._on_config_update))
        self._ch.on("cmd.suspend", self._on_suspend)
        self._ch.on("cmd.resume", self._on_resume)
        self._ch.on("cmd.close", self._on_close)
        # §6.3 L404 重连对齐：FSM／快照／播放状态／命令结果（上行水位对账在 JavaChannel 内）
        self._ch.on("session.resync", self._on_resync)
        # §6.3 L395 上行事件：SDK 一次 speech 完成即一轮响应落地，据此上报
        # bot.transcript／playback.finished／response.done。Java 的 responseGenerating 复位、
        # record(ASSISTANT) 轮次留档与 afterTurn 后置技能全链都依赖它们，缺了就整链死。
        self._session.on("speech_created", self._on_speech_created)
        self._session.on("conversation_item_added", self._on_conversation_item_added)
        # 收号：AudioSocket DTMF 帧经控制通道上行 media.dtmf，Java 侧收号节点阻塞消费
        self._media.on_dtmf = self._on_dtmf

    def _spawn(self, coro: Any) -> asyncio.Task:
        task = asyncio.ensure_future(coro)
        self._tasks.add(task)
        task.add_done_callback(self._tasks.discard)
        return task

    def _dedup(self, handler: Callable[[Any], None]) -> Callable[[Any], None]:
        """命令幂等包装：同一 ``commandId`` 只执行一次（§6.3 L404「不重播 greeting、不重跑工具」）。

        重连后 Java 经 ``session.resync`` 回放命令结果，:meth:`_on_resync` 据此预填已处理集合；
        此后同一命令即使重达也不再产生第二次副作用。
        """
        def wrapped(msg: Any) -> None:
            command_id = getattr(msg, "commandId", None)
            if command_id is not None and not self._mark_handled(command_id):
                logger.info("【命令】重复命令已忽略 commandId=%s type=%s", command_id, msg.type)
                return
            handler(msg)
        return wrapped

    def _mark_handled(self, command_id: str) -> bool:
        """登记一条已处理命令（有界，超出按插入序淘汰最旧）；返回是否为首次登记。"""
        if command_id in self._handled:
            return False
        _bounded_put(self._handled, command_id, None)
        return True

    # ---- §6.3 上行：响应／播放完成事件 ----
    def _on_speech_created(self, ev: Any) -> None:
        handle = ev.speech_handle
        self._state.responses.register(handle, self._state.snapshot_id, self._state.generation)
        try:
            handle.add_done_callback(lambda done: self._spawn(self._finish_speech(done)))
        except Exception as exc:
            logger.warning("【响应】speech 完成回调挂载失败：%s", exc)

    def _on_conversation_item_added(self, ev: ConversationItemAddedEvent) -> None:
        item = ev.item
        if isinstance(item, llm.ChatMessage) and item.role == "assistant":
            self._state.responses.on_assistant_message(item)

    async def _finish_speech(self, handle: Any) -> None:
        response = self._state.responses.finish(handle)
        if response is None:
            return
        # 空回复可能在 Java 返回 response.accepted 前就已生成结束。
        await response.settled.wait()
        if not response.released.is_set():
            return
        if (response.generation != self._state.generation
                or response.snapshot_id != self._state.snapshot_id):
            return
        await self._on_speech_done(handle, response.response_id, response)

    async def _on_speech_done(self, handle: Any, resp_id: str, response: ResponseScope | None = None) -> None:
        """一轮响应落地：按 Java 消费顺序上报 bot.transcript → playback.finished → response.done。

        Java 在 response.done 时留档并触发 ``afterTurn``，文本和音频收尾必须先到达。
        通话明细、回复后技能与上下文账本消费同一份**全量生成文本**：被打断时 SDK 只把已播
        片段写进 chat_ctx，按片段留档会让下一轮恢复出来的历史缺半句。副作用是客户没听到的
        内容也可能出现在通话明细里，这是已确认接受的取舍。

        ``status`` 取 SDK 权威终态：被打断→interrupted（Java 据此补置打断标记，让 afterTurn
        读到正确的 isInterrupted）、生成异常→failed、否则 completed。
        """
        status = "failed" if handle.exception() is not None else (
            "interrupted" if handle.interrupted else "completed"
        )
        # 留档与通话明细一律记模型生成的全文：被打断时 SDK 只把已播片段写进 chat_ctx，
        # 按已播片段入账会让下一轮恢复出来的历史缺半句，模型接着模仿这半句越说越短。
        text = self._state.responses.reply_text(handle, response)
        turn_seq = response.turn_seq if response else self._state.turn_seq
        snapshot_id = response.snapshot_id if response else self._state.snapshot_id
        # 取消的 TTS 生成器未必正常走到段尾，完成事件前仍须结束本响应的 PCM 段。
        try:
            await self._agent._archiver.close_bot(resp_id)
        except Exception as exc:
            logger.warning("【归档】响应段收尾失败：%s", exc)
        if response is not None and (response.generation != self._state.generation
                                    or response.snapshot_id != self._state.snapshot_id):
            return
        for item in handle.chat_items:
            metrics = getattr(item, "metrics", None) or {}
            if "e2e_latency" in metrics:
                logger.info("【端到端耗时】用户说完→服务端首帧 %.0fms（本条在播放结束后汇报，不含电话下行）responseId=%s speech_id=%s",
                            metrics["e2e_latency"] * 1000, resp_id, handle.id)
                break
        try:
            if text:
                await self._ch.send(
                    "bot.transcript",
                    responseId=resp_id,
                    snapshotId=snapshot_id,
                    turnSeq=turn_seq,
                    text=text,
                    final=True,
                )
            for msg_type in ("playback.finished", "response.done"):
                await self._ch.send(
                    msg_type,
                    responseId=resp_id,
                    snapshotId=snapshot_id,
                    turnSeq=turn_seq,
                    status=status,
                )
            logger.info(
                "【响应】response.done 已上报 responseId=%s status=%s text=%d字", resp_id, status, len(text)
            )
            # §6.4 L417-418：此刻才把 assistant 文本／业务注入入账。放在
            # response.done **之后**，不打乱 Java 依赖的 bot.transcript→playback.finished→response.done 硬顺序。
            await self._report_assistant(resp_id, text, status)
        except Exception as exc:  # noqa: BLE001 通道已关／拥塞：只记事件，Java 侧另有超时与心跳兜底
            logger.warning("【响应】本轮收尾事件未送达 responseId=%s：%s", resp_id, exc)

    async def _report_assistant(self, resp_id: str, text: str, status: str) -> None:
        """可恢复上下文入账本轮回复（全量生成文本）和打断状态。

        系统播报（``cmd.speak_*``）标记为**业务注入**并关联 commandId／responseId：恢复时按
        assistant 灌入，不会被当成新用户转写重复触发拦截（L418）。
        """
        command_id = self._injections.pop(resp_id, None)
        if not text:
            return
        item = (_ctx_injection(text, command_id, resp_id) if command_id
                else _ctx_message("assistant", text))
        if status == "interrupted":
            # 文本本身已是全量，只标打断状态供 Java 的 afterTurn 与恢复路径判断。
            item["interrupted"] = True
        await _report_context(self._ch, self._state, [item])

    # ---- 响应门控：response.created → 等 response.accepted 才放行 ----
    async def _gated(
        self, *, response_id: str, system: bool, text: str | None = None,
        instructions: str | None = None, command_id: str | None = None,
        allow_interruptions: bool = True,
    ) -> None:
        """系统播报的响应门控：``response.created`` → 等 ``response.accepted`` 才放行。

        ``response_id`` 由 Java 在 ``cmd.speak_*``／``cmd.start_conversation`` 命令里**预分配**，
        必须原样回呈——Java 的 ``response.accepted`` 按 ``responseId`` 关联，自造 ID 会永失配。
        """
        self._state.response_id = response_id
        snapshot_id, generation = self._state.snapshot_id, self._state.generation
        if command_id:
            # 记住本轮是业务注入（responseId → commandId）：收尾时据此把已播出文本标为
            # business_instruction（§6.4 L418）。
            _bounded_put(self._injections, response_id, command_id)
        accepted_fut = self._ch.expect(("response.accepted", "responseId", response_id))
        await self._ch.send(
            "response.created",
            reqId=self._state.req_id or _new_id("req"),
            responseId=response_id,
            utteranceId=self._state.utterance_id,
            snapshotId=snapshot_id,
            system=system,
            attemptId=None,
        )
        try:
            accepted = await accepted_fut
        except ChannelClosed:
            logger.warning("【响应】控制失联，丢弃候选 responseId=%s", response_id)
            return
        if (snapshot_id != self._state.snapshot_id or generation != self._state.generation
                or self._state.suspended):
            return
        gate = accepted.gate if accepted.accepted else "discard"
        self._state.turn_seq = accepted.turnSeq  # Java 权威轮次序号：后续 §6.3／§6.4 上行均携带
        if gate == "release":
            self._emit(resp_id=response_id, text=text, instructions=instructions,
                       allow_interruptions=allow_interruptions)
        elif gate == "hold":
            # 挂起，等 cmd.playback_gate(release) 再播（§6.5 L434）
            self._held[response_id] = (text, instructions, allow_interruptions)
            logger.info("【响应】hold 挂起，等 playback_gate responseId=%s", response_id)
        else:  # discard／未采纳
            logger.info("【响应】未采纳（gate=%s），丢弃不播 responseId=%s", gate, response_id)

    def _emit(self, *, resp_id: str, text: str | None, instructions: str | None,
              allow_interruptions: bool = True) -> None:
        if self._state.suspended:  # 人工期间不播出
            return
        response = ResponseScope(self._state.snapshot_id, self._state.generation,
                                 response_id=resp_id, req_id=self._state.req_id,
                                 utterance_id=self._state.utterance_id, turn_seq=self._state.turn_seq)
        response.released.set()  # _emit 仅在 Java release 后调用
        response.settled.set()
        self._state.responses.emitting = response
        try:
            if instructions is not None:
                self._session.generate_reply(instructions=instructions, allow_interruptions=allow_interruptions)
            elif text is not None:
                response.generated_text = text
                if not allow_interruptions:
                    response.closing_text = text
                self._session.say(text, allow_interruptions=allow_interruptions)
        finally:
            self._state.responses.emitting = None

    # ---- 下行命令 handler（同步；需 await 的转后台任务）----
    def _on_start_conversation(self, msg: Any) -> None:
        # 开场文本由 Java 组合下发（msg.text 权威）；空文本表示无固定开场白，转指令式主动开场。
        # commandId 用 getattr 取：契约上有，但既有测试替身只造 responseId／text。
        cmd_id = getattr(msg, "commandId", None)
        if msg.text:
            self._spawn(self._gated(response_id=msg.responseId, system=True, text=msg.text,
                                    command_id=cmd_id))
        else:
            self._spawn(
                self._gated(response_id=msg.responseId, system=True,
                            instructions=_GREETING_INSTRUCTION, command_id=cmd_id)
            )

    def _on_speak_text(self, msg: Any) -> None:
        # Java allowInterruptions=true 时下发 null；None 须视为 True，否则收号期强制关断失效
        allow = (msg.allowInterruptions is not False) and not self._state.collecting
        self._spawn(self._gated(response_id=msg.responseId, system=True, text=msg.text,
                                command_id=getattr(msg, "commandId", None),
                                allow_interruptions=allow))

    def _on_speak_instruction(self, msg: Any) -> None:
        allow = (msg.allowInterruptions is not False) and not self._state.collecting
        self._spawn(self._gated(response_id=msg.responseId, system=True, instructions=msg.text,
                                command_id=getattr(msg, "commandId", None),
                                allow_interruptions=allow))

    def _on_collecting(self, msg: Any) -> None:
        self._state.collecting = bool(msg.collecting)
        # SDK 的 VAD 暂停/打断只看 speech_handle.allow_interruptions（不经 stt_node 过滤）：
        # 收号期间关断当前在播 handle，后续 speak 亦强制不可打断；收号结束恢复
        handle = self._session.current_speech
        if handle is not None and not handle.interrupted and not handle.done():
            handle.allow_interruptions = not self._state.collecting
        logger.info("【收号】collecting=%s（屏蔽本地 barge-in/预飞/轮次提交，handle 可打断=%s）",
                    self._state.collecting, not self._state.collecting)

    def _on_cancel(self, msg: Any) -> None:
        logger.info("【打断】收到 Java 取消响应 responseId=%s utteranceId=%s", msg.responseId, msg.utteranceId)
        if msg.responseId:
            self._held.pop(msg.responseId, None)  # 丢弃挂起中的候选
            response = self._agent._pending_response
            if response is not None and response.response_id == msg.responseId:
                self._state.responses.cancel_response(response, "cancel_response")
            else:
                self._state.responses.cancel_by_id(msg.responseId, "cancel_response")

    def _on_playback_gate(self, msg: Any) -> None:
        held = self._held.pop(msg.responseId, None)
        if held is None:
            return
        if msg.gate == "release":
            text, instructions, allow_interruptions = held
            self._emit(resp_id=msg.responseId, text=text, instructions=instructions,
                       allow_interruptions=allow_interruptions)
        # discard：直接丢弃（已从 _held 移除）

    def _on_config_update(self, msg: Any) -> None:
        # 乐观并发：expectedSnapshotId 必须等于当前快照，否则本更新基于陈旧快照（人工期间
        # 已被别处推进），拒绝以免把配置回退到旧代次（§10.3 配置快照与旧代次事件联合测试）。
        if msg.expectedSnapshotId != self._state.snapshot_id:
            logger.warning(
                "【配置】陈旧更新已拒绝 expected=%s current=%s",
                msg.expectedSnapshotId, self._state.snapshot_id,
            )
            return
        # 推进快照；工具集由 Java 合并后下发，重建桥接工具（仍不本地执行）
        self._state.snapshot_id = msg.snapshotId
        self._state.context_version += 1  # 快照变更：作废在途候选（作用域失配即拒绝采纳）
        self._agent._invalidate_gate("config_changed")
        tools = _build_bridge_tools(self._ch, self._state, tuple(msg.tools))
        # update_tools 是协程；下行 handler 由 JavaChannel 同步回调，必须 _spawn 到事件循环
        # 执行，否则协程永不 await、工具热替换静默失效（并触发 never-awaited 警告）。
        self._spawn(self._agent.update_tools(tools))
        logger.info("【配置】已更新 snapshot=%s tools=%d", msg.snapshotId, len(tools))
        # ponytail: instructions／toolChoice 的热替换依赖 SDK 运行期语义，
        #   留待阶段5真实环境联调时按 update_chat_ctx／generate_reply(tool_choice=) 接入。

    def _on_suspend(self, msg: Any) -> None:
        if msg.generation != self._state.generation:
            return
        if msg.commandId != self._last_suspend_id:
            self._last_suspend_id = msg.commandId
            self._suspend_task = self._spawn(self._suspend())
        self._spawn(self._ack_suspend(msg.commandId, self._suspend_task))

    async def _suspend(self) -> None:
        self._state.suspended = True
        self._held.clear()
        self._ch.abandon_function_calls()
        self._agent._invalidate_gate("suspend")
        self._session.clear_user_turn()
        self._session.interrupt(force=True)
        await self._media.disconnect(CloseReason.SUSPEND)

    async def _ack_suspend(self, command_id: str, task: asyncio.Task) -> None:
        await task
        try:
            await self._ch.send("command.ack", commandId=command_id, status="completed")
        except ChannelClosed:
            pass

    def _on_resume(self, msg: Any) -> None:
        # generation 已由 JavaChannel._on_text 依 cmd.resume 推进；快照随恢复一并接管
        # （Resume 携带 snapshotId）：人工期间 Java 可能已编辑配置，恢复后必须切到新快照，
        # 否则候选作用域仍绑旧 snapshotId，工具／响应门控全部失配（§6.5 快照恢复）。
        self._state.generation = self._ch.generation
        self._state.snapshot_id = msg.snapshotId
        self._state.suspended = True  # 等上下文和新话路就绪后再接收用户发言
        self._ch.abandon_function_calls()
        self._agent._invalidate_gate("generation_changed")  # 旧代次候选不得跨恢复存活
        # 恢复顺序是硬约束：**先**灌回已确认上下文，**再**重绑新 SIP 腿——承接话术必须在 AI
        # 已有记忆之后才播出，否则「我们继续刚才的话题」后面接的是一片空白（§7.3 step4-5）。
        # AGI 媒体连接要等 Java connect() 返回后才建立，故整链必须异步（同步返回时不得抢报 media_ready）。
        self._spawn(self._after_resume(msg))
        logger.info("【回AI】resume，generation=%d snapshot=%s 上下文=%d条@v%s",
                    self._state.generation, msg.snapshotId,
                    len(getattr(msg, "context", ()) or ()), getattr(msg, "contextVersion", 0))

    async def _after_resume(self, msg: Any) -> None:
        """回切恢复链：先回灌确认上下文，再认领本代电话连接（§7.3 step4-5）。

        回灌失败只如实报错、**不阻断重绑**：宁可 AI 以空记忆承接（有日志为证），
        也不能让 caller 永远接不回 AI（那等于整通电话卡死在人工段之后）。
        """
        try:
            await self._restore_context(msg)
        except Exception as exc:  # noqa: BLE001 恢复失败不得卡死重绑链
            logger.error("【回AI】确认上下文回灌失败，AI 将以空记忆承接：%s", exc)
        if msg.nextGeneration == self._state.generation:
            self._session.clear_user_turn()
            self._session.input.audio = _telephone_input(self._agent, self._media, reset=True)
            await self.bind_phone_media(RESUME_MEDIA_TIMEOUT_S)

    async def _restore_context(self, msg: Any) -> None:
        """把 ``cmd.resume`` 回放的已确认上下文灌进 agent 记忆（§6.4 L417-418、§7.3 step4）。

        **按 itemId 幂等**：复用分支是同一 agent 进程，:attr:`_SessionState.ctx_reported` 完好，
        回放条目全部命中即整批跳过（chat_ctx 本来就对）；重派／重建分支是全新进程，集合为空，
        全量灌入——正是「新 agent 为 fresh」时必须补的记忆。
        已生成但未播放的文字由上下文条目标记，回放时仍区分用户实际听到的部分。
        """
        items = tuple(getattr(msg, "context", ()) or ())
        fresh = [it for it in items if it.itemId not in self._state.ctx_reported]
        if not fresh:
            logger.info("【回AI】resume 无需回灌上下文（%d 条均已在本 agent 记忆中）", len(items))
            return
        chat_ctx = self._agent.chat_ctx.copy()
        for it in fresh:
            _apply_context_item(chat_ctx, it, self._state.responses)
        await self._agent.update_chat_ctx(chat_ctx)
        for it in fresh:
            _bounded_put(self._state.ctx_reported, it.itemId, None)
        logger.info("【回AI】已回灌确认上下文 %d/%d 条 contextVersion=%s",
                    len(fresh), len(items), getattr(msg, "contextVersion", 0))

    def _on_close(self, msg: Any) -> None:
        self._state.suspended = True
        self._held.clear()
        self._agent._invalidate_gate("close")
        self._session.shutdown(drain=False)
        logger.info("【终结】cmd.close reason=%s", msg.reasonCode)

    # ---- §6.3 L404 重连对齐：resync 回放 ----
    def _on_resync(self, msg: Any) -> None:
        """重连后按 owner 权威状态对齐：FSM／快照／播放状态／命令结果。

        ``snapshotId`` 不符，或 resync 来自**更旧**代次，即判状态无法对齐——按方案终止本 AI 媒体代次
        并上报 ``session.error`` 交 Java 收尾，绝不带着不一致的门控状态继续通话（把旧快照的候选放进
        新代次比挂断更糟）。``msg.generation`` **领先**本地是合法的：恢复期重绑可能先于 ``cmd.resume``
        到达，此时只告警，随后到达的 resume 会把代次对齐。
        """
        if msg.snapshotId != self._state.snapshot_id or msg.generation < self._ch.generation:
            logger.error(
                "【重连】resync 状态无法对齐，终止本 AI 媒体代次 snapshot(%s→%s) generation(%s→%s)",
                self._state.snapshot_id, msg.snapshotId, self._ch.generation, msg.generation,
            )
            self._held.clear()
            self._agent._invalidate_gate("resync_misaligned")
            self._session.interrupt(force=True)
            self._spawn(self._report_misaligned())
            return
        if msg.generation > self._ch.generation:
            logger.warning("【重连】resync 代次领先本地（cmd.resume 在途）%s→%s",
                           self._ch.generation, msg.generation)
        # 命令结果回放：已受理／已完成的命令一律计入已处理，重连后即使重达也不重播 greeting／不重跑工具。
        for result in msg.commands:
            self._mark_handled(result.commandId)
        self._align_playback(msg)
        # §6.4 L411：先对账收包水位，再补发有界缓存中的缺块（best-effort，不影响通话）
        self._spawn(self._resend_pcm(msg))
        if msg.generation == self._state.generation and self._media.claimed:
            self._spawn(self._report_media_ready())
        logger.info("【重连】resync 已对齐 phase=%s snapshot=%s 命令=%d 播放=%s/%s 音频水位=%d",
                    msg.phase, msg.snapshotId, len(msg.commands),
                    msg.playbackResponseId, msg.playbackGate, len(msg.audioWatermarks))

    def _align_playback(self, msg: Any) -> None:
        """按 resync 的播放状态收敛本地 hold 表（§6.3 L404「播放状态」）。

        Java 是门控权威且只认最近一路 ``playbackResponseId``，故本地其余挂起候选必已陈旧
        （其 ``cmd.playback_gate`` 永不会再到），直接丢弃以免永久滞留。对那一路则按回放的 gate
        放行／继续持有／丢弃——``hold`` 必须**保留**挂起项：复用 :meth:`_on_playback_gate` 会先 pop
        再判 gate，回放 hold 反而把候选丢掉。
        """
        live = msg.playbackResponseId
        for rid in [k for k in self._held if k != live]:
            self._held.pop(rid, None)
            logger.info("【重连】丢弃陈旧挂起候选 responseId=%s（owner 播放状态已在 %s）", rid, live)
        if live is None or live not in self._held:
            return
        if msg.playbackGate == "release":
            text, instructions, allow_interruptions = self._held.pop(live)
            self._emit(resp_id=live, text=text, instructions=instructions,
                       allow_interruptions=allow_interruptions)
        elif msg.playbackGate == "discard":
            self._held.pop(live, None)

    async def _resend_pcm(self, msg: Any) -> None:
        """按 resync 回告的收包水位补发在途段的 PCM 缺块（§6.4 L411）。

        best-effort：补块只为轮次留档更完整，整通录音主档始终是 Asterisk MixMonitor（§6.4 L419）。
        补不回或补发失败都只记运维事件——缺口由 ``audio.end`` 对账如实标记（§6.4 L414），
        不因留档问题阻断真实通话。
        """
        try:
            watermarks = {m.streamId: m.chunks for m in msg.audioWatermarks}
            missing = self._agent._archiver.resend_missing(watermarks)
            for stream_id, chunk_seq, pcm in missing:
                await self._ch.send_pcm(stream_id, chunk_seq, pcm)
            if missing:
                logger.info("【重连】已补发 %d 个 PCM 缺块（水位覆盖 %d 路在途流）",
                            len(missing), len(watermarks))
        except Exception as exc:  # noqa: BLE001 留档补块失败不得影响通话
            logger.warning("【重连】PCM 缺块补发失败：%s", exc)

    async def _report_misaligned(self) -> None:
        """上报 ``session.error`` 令 Java 终止该 AI 媒体代次并执行恢复或收尾（§6.3 L404）。"""
        try:
            await self._ch.send("session.error", reasonCode="resync_misaligned")
        except Exception as exc:  # noqa: BLE001 通道可能已不可用，Java 侧重连看门狗另有兜底收敛
            logger.warning("【重连】resync 失配上报未送达：%s", exc)

    async def bind_phone_media(self, timeout: float = 10.0) -> None:
        try:
            if not await self._media.claim(timeout):
                logger.error("【AudioSocket】等待话路连接超时 generation=%d", self._state.generation)
                await self._ch.send("session.error", reasonCode="media_bind_timeout")
                return
            self._state.suspended = False
            await self._report_media_ready()
        except ChannelClosed:
            logger.warning("【AudioSocket】控制失联，媒体未上报就绪")

    async def _report_media_ready(self) -> None:
        try:
            await self._ch.send("session.media_ready", snapshotId=self._state.snapshot_id,
                                roomSid=await self._room.sid, audioSocketUuid=str(self._media.uuid))
        except ChannelClosed:
            pass

    def _on_dtmf(self, digit: str) -> None:
        if digit:
            self._spawn(self._send_dtmf(digit))

    async def _send_dtmf(self, digit: str) -> None:
        try:
            await self._ch.send("media.dtmf", digit=digit)
        except ChannelClosed:
            pass

    async def aclose(self) -> None:
        for task in list(self._tasks):
            task.cancel()
        if self._tasks:
            await asyncio.gather(*self._tasks, return_exceptions=True)
        self._tasks.clear()
        self._held.clear()
        # §6.4：把未收尾的归档段如实收掉（发 audio.end 让 Java 按实收对账），不留悬挂段。
        # 此时控制通道尚未关（_cleanup 先 controller 后 channel），仍可将尾块写出。
        try:
            await self._agent._archiver.aclose()
        except Exception as exc:  # noqa: BLE001 归档收尾失败不得阻断清理链
            logger.warning("【归档】会话收尾失败：%s", exc)


async def _await_hello(channel: JavaChannel, timeout: float = HANDSHAKE_TIMEOUT_S) -> Any:
    """等待 Java 下发 ``session.hello``（含已校验 SessionConfig 与 reconnectToken）。"""
    loop = asyncio.get_running_loop()
    fut: asyncio.Future = loop.create_future()

    def _on_hello(msg: Any) -> None:
        if not fut.done():
            fut.set_result(msg)

    channel.on("session.hello", _on_hello)  # 注册先于 connect，避免 hello 早到丢失
    return await asyncio.wait_for(fut, timeout)


def _agent_identity(room: rtc.Room) -> str:
    return room.local_participant.identity


def prewarm(proc: JobProcess) -> None:
    """worker 进程启动即加载本地模型（每进程一次，进房前完成）。"""
    # cli 的 setup_logging 会把 root 压回 INFO，这里重新抬到 DEBUG 全量落盘
    setup_logging()
    proc.userdata["vad"] = silero.VAD.load()
    try:
        from .voxlock_input import load_voxlock
        load_voxlock()  # VoxLock 目标说话人提取（防旁人打断主力，进程级共享预加载）
    except Exception as exc:  # noqa: BLE001
        logger.warning("【VoxLock】预热失败: %s", exc)


def _telephone_input(agent: SmartCallAgent, media: AudioSocket, *, reset: bool = False) -> AudioInput:
    source: AudioInput = media.input
    # 防旁人打断开启时插入 VoxLock 目标说话人提取（模型无关；VoxLock 不可用内部直通兜底）
    if agent._cfg.runtime.speaker_gate.enabled:
        source = VoxLockInput(source, lambda: agent._playing_speech() is not None)
    if agent._aec is None:
        return source
    if reset:
        aec = agent._cfg.runtime.aec
        agent._aec = EchoCanceller(stream_delay_ms=aec.delay_ms, noise_suppression=aec.noise_suppression,
                                  high_pass_filter=aec.high_pass)
    return EchoCancelledInput(source, agent._aec, None)


async def _start_audio_session(
    session: AgentSession, agent: SmartCallAgent, room: rtc.Room,
    media: AudioSocket, resources: PipelineResources,
) -> None:
    session.input.audio = _telephone_input(agent, media)

    def render(pcm: bytes) -> None:
        if agent._aec is not None:
            agent._aec.push_render(rtc.AudioFrame(pcm, SAMPLE_RATE, 1, len(pcm) // 2))

    media.render = render
    # 仅禁用 text_output 会一起移除 RoomIO 的 TranscriptSynchronizer，导致打断时
    # SDK 把全部已生成文本当作已播出文本。保留同一同步器，但不接房间转写发布器。
    synchronizer = resources.push_closeable(TranscriptSynchronizer(
        next_in_chain_audio=media.output,
        next_in_chain_text=None,
    ), label="local transcript synchronizer")
    observed = ObservedAudioOutput(synchronizer.audio_output, agent._observe_playback)
    observed.on("playback_started", lambda ev: agent._observe_playback("first_frame", ev.created_at))
    observed.on("playback_progressed", agent._observe_playback_progress)
    observed.on("playback_finished", lambda ev: agent._observe_playback(
        "interrupted_playout_finished" if ev.interrupted else "playout_finished",
    ))
    session.output.audio = observed
    session.output.transcription = synchronizer.text_output
    await session.start(
        agent=agent,
        room=room,
        room_options=RoomOptions(audio_input=False, audio_output=False, text_input=False,
                                 text_output=False, close_on_disconnect=False, delete_room_on_close=False),
        session_host=False,
        record=False,
    )


async def entrypoint(ctx: JobContext) -> None:
    setup_logging()
    watchdog = start_loop_watchdog()

    # Task.cancel 是 builtin（无 __code__）且返回 bool（不可 await），而 add_shutdown_callback
    # 会反射 callback.__code__ 并在兜底分支 await 回调，故必须包成 async 闭包再注册。
    async def _stop_watchdog() -> None:
        watchdog.cancel()

    ctx.add_shutdown_callback(_stop_watchdog)

    meta = _parse_metadata(ctx.job.metadata)
    bind_record_id(meta.session_id)

    channel = JavaChannel(session_id=meta.session_id, bootstrap_token=meta.bootstrap_token)
    resources = PipelineResources()
    controller: _CallController | None = None
    session: AgentSession | None = None
    cleanup_lock = asyncio.Lock()
    logger.info("【会话】连接控制通道 session=%s", meta.session_id)

    async def _cleanup() -> None:
        # 初始化失败与框架 shutdown 可能同时进入，串行清理；先停 SDK 的生产任务，
        # 再收归档／控制通道，最后关模型连接池，避免清理期间仍有任务使用已释放资源。
        async with cleanup_lock:
            if session is not None:
                await session.aclose()
            if controller is not None:
                await controller.aclose()
            await channel.aclose()
            await resources.aclose()

    ctx.add_shutdown_callback(_cleanup)

    try:
        hello_fut = asyncio.ensure_future(_await_hello(channel))
        await channel.connect()
        hello = await hello_fut  # 握手前不连模型：先拿 Java 权威快照
        cfg: SessionConfig = hello.config
        logger.info("【会话】收到 hello：%s", summary(cfg))

        state = _SessionState(cfg.snapshotId, channel.generation)
        state.suspended = hello.generation > 1  # 重派的 Agent 等 cmd.resume 恢复上下文和媒体
        pipeline = await build_pipeline(cfg, resources)  # 按注册键构建三件套，无厂商分支

        rt = cfg.runtime
        logger.info(
            "【会话参数】VAD静音=%dms 端点=%s/%d~%dms 预生成=%s TTS预合成=%s 预飞抢跑=%s "
            "打断最短=%dms min_words=%d 误打断恢复=%s AEC=%s 输入帧=%dms",
            rt.vad.silence_duration_ms, rt.endpointing.detector,
            rt.endpointing.min_delay_ms, rt.endpointing.max_delay_ms,
            rt.preemptive.enabled, rt.preemptive.preemptive_tts, config.STT_PREFLIGHT_ENABLED,
            rt.interruption.min_duration_ms, rt.interruption.min_words,
            rt.interruption.resume_false_interruption, rt.aec.enabled, _PHONE_FRAME_MS,
        )
        local_vad = ctx.proc.userdata["vad"]
        # 必须在包装前调用：PauseObservingVAD 只转发流事件与 metrics，不代理 update_options。
        local_vad.update_options(
            activation_threshold=rt.vad.threshold,
            deactivation_threshold=rt.vad.deactivation_threshold,
            min_silence_duration=rt.vad.silence_duration_ms / 1000,
            min_speech_duration=rt.vad.min_speech_duration_ms / 1000,
            prefix_padding_duration=rt.vad.prefix_padding_ms / 1000,
        )
        # 预飞抢跑开启时包一层只读抽头，把 VAD 停顿事件喂给 SpeechPause 以收紧稳定窗；
        # 抽头是共享 silero 实例上的 metrics 监听器，必须登记释放。
        speech_pause = SpeechPause() if config.STT_PREFLIGHT_ENABLED else None
        # voxlock_only：VoxLock 提取主叫即可；VoxLock 不可用等同关闭防旁人打断（直通普通打断）
        voxlock_ok = False
        if rt.speaker_gate.enabled:
            try:
                from .voxlock_input import load_voxlock
                await asyncio.to_thread(load_voxlock)
                voxlock_ok = True
            except Exception as exc:  # noqa: BLE001
                logger.warning("【旁人防护】VoxLock 不可用(%s)，等同关闭防旁人打断（直通普通打断）", exc)
        logger.info("【旁人防护】voxlock=%s", voxlock_ok)
        th = turn_handling(rt)
        if rt.endpointing.detector == "multilingual":
            th["turn_detection"] = _SafeMultilingualModel()  # 语义端点检测（本地 ONNX，多语言）
        else:
            th["turn_detection"] = rt.endpointing.detector
        th["preemptive_generation"] = preemptive_options(rt)
        th["interruption"]["enabled"] = rt.interruption.enabled

        agent = SmartCallAgent(session_cfg=cfg, channel=channel, state=state, speech_pause=speech_pause)
        session_vad = local_vad
        if speech_pause is not None:
            session_vad = resources.push_closeable(PauseObservingVAD(
                local_vad, speech_pause, None
            ), label="observing vad")
        resources.push_closeable(agent._prepared_synthesis, label="prepared synthesis")
        session = AgentSession(
            stt=pipeline.stt,
            llm=pipeline.llm,
            tts=pipeline.tts,
            vad=session_vad,
            turn_handling=th,
            # Markdown 与表情只在语音侧过滤，普通文本继续流式送入 TTS。
            tts_text_transforms=PHONE_TTS_TEXT_TRANSFORMS,
            # 电话回声在话路侧已消除时 Java 下发 0，避免框架预热期把开场白前几秒静音
            aec_warmup_duration=aec_warmup_seconds(rt),
        )
        def on_media_disconnect(reason: CloseReason) -> None:
            if reason != CloseReason.SUSPEND:
                ctx.shutdown(reason=f"AudioSocket {reason}")

        media = resources.push_closeable(AudioSocket(on_media_disconnect), label="telephone media")
        try:
            port = await media.start(config.AUDIOSOCKET_PORT_RANGE)
        except OSError:
            with suppress(ChannelClosed):
                await channel.send("session.error", reasonCode="media_listen_failed")
                await channel.flush()
            raise

        async def on_control_terminal() -> None:
            await media.disconnect(CloseReason.ERROR)
            session.shutdown(drain=False)

        channel.on_terminal(on_control_terminal)
        controller = _CallController(
            channel=channel, session_cfg=cfg, session=session, agent=agent, state=state,
            media=media, room=ctx.room,
        )
        controller.register()
        latency = LatencyAggregator()
        session.on("metrics_collected", lambda ev: latency.feed(ev.metrics))
        session.on("user_state_changed", agent._on_user_state_changed)
        session.on("agent_false_interruption", lambda ev: logger.info("【打断】误打断判定 resumed=%s", ev.resumed))
        session.on("close", lambda ev: ctx.shutdown(reason=f"agent session closed: {ev.reason.value}"))

        await _start_audio_session(session, agent, ctx.room, media, resources)
        await ctx.connect()

        await channel.send(
            "session.prepared",
            snapshotId=cfg.snapshotId,
            roomSid=await ctx.room.sid,
            agentIdentity=_agent_identity(ctx.room),
            audioSocketUuid=str(media.uuid),
            audioSocketHost=config.AUDIOSOCKET_ADVERTISE_HOST,
            audioSocketPort=port,
        )
        if hello.generation == 1:
            await controller.bind_phone_media()
        # 开场白／多轮／打断／转人工均由 Java 下行命令驱动；entrypoint 返回后框架
        # 依房间连接维持 job，shutdown 回调负责逆序清理（不在此 finally 提前释放）。
    except Exception as exc:
        if isinstance(exc, PrewarmFailure):
            try:
                await channel.send("session.error", reasonCode=f"{exc.kind}_prewarm_failed")
                await channel.flush()
            except ChannelClosed:
                pass
        # 握手／构建／进房任一失败：立即释放已登记资源并把异常抛回框架结束 job
        await _cleanup()
        raise


if __name__ == "__main__":
    # 赶在 livekit cli 接管日志前装好文件 handler，worker 注册／推理进程等框架内部
    # 日志从第一行起就有完整留底（控制台交给 cli 自己装）
    setup_logging(console=False)
    cli.run_app(
        WorkerOptions(
            entrypoint_fnc=entrypoint,
            prewarm_fnc=prewarm,
            # SDK 不会读取 apps.config 的默认值；显式注入，与 SIP/令牌服务保持一致。
            ws_url=config.LIVEKIT_URL,
            api_key=config.LIVEKIT_API_KEY,
            api_secret=config.LIVEKIT_API_SECRET,
            # macOS spawn imports the SDK/model plugins before prewarm runs.
            # Warm a job process before registration so a call does not pay
            # cold import time inside Java's 30-second prepared window.
            num_idle_processes=1,
            initialize_process_timeout=60.0,
            # 显式命名派发：Java owner 的 CreateAgentDispatch 指名派单；缺少有效
            # Java 绑定的任务由 worker 拒绝（§6.5 L441）。
            agent_name=config.AGENT_NAME,
        )
    )
