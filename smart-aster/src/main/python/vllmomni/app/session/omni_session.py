"""会话编排核心：一条 WebSocket 连接 = 一个 :class:`OmniSession` 实例。

职责与并发模型
----------------

单个会话内跑三条常驻协程，全部事件经由**同一条有序出站队列**下发，从而保证
Java 侧 ``BailianRealtimeOmniV3Session.dispatch()`` 看到的事件顺序与真实语义一致：

==============  ==========================================================
协程            职责
==============  ==========================================================
``_sender_loop`` 出站串行化 + 过期音频丢弃（按 ``audio_epoch`` 判定）
``_audio_pump``  上行音频 → VAD（线程池，保序）→ 轮次事件 → 自动应答
``_watchdog``    空闲超时回收僵死连接
==============  ==========================================================

轮次状态机（与 Java 侧竞态字段一一对应）
----------------------------------------

::

    append ──VAD start──► speech_started ──(抢占)──► 取消活跃响应 + 抬升 audio_epoch
                              │
                          VAD stop
                              ▼
                        speech_stopped ──► [ASR 等待 ≤ pre_response_wait_ms]
                              │                    │
                              │                    └─► input_audio_transcription.completed
                              ▼
                        response.created  ──► audio.delta* / transcript.delta*
                              │                    function_call_arguments.done*
                              ▼
                        response.done(status)

Java 侧 ``autoResponsePending`` 在 ``speech_stopped`` 置位、在 ``response.created``
或 ``response.done`` 复位。**因此每一次 ``speech_stopped`` 最终必须收敛出
``response.created``**，否则 Java 的 ``sendTextAndRespond`` 会把后续所有系统播报
永久暂缓在 ``pendingInjectText`` 中导致机器人静默。本模块据此确立两条不变式：

1. 用户打断（``speech_started``）**不**撤销待应答轮次——待应答轮次照常收敛出
   ``response.created``，新生成的响应再由下一次打断中止；
2. 待应答轮次只会被**更新的一句 ``speech_stopped``** 或客户端 ``response.cancel``
   取代，前者必然带来新的 ``response.created``，后者以良性错误回执让 Java 自行归位。
"""

from __future__ import annotations

import asyncio
import contextlib
import json
import logging
import time
from concurrent.futures import Executor
from typing import Any, Awaitable, Callable, Coroutine, Dict, List, Optional, Set

from .. import audio as audio_util
from ..asr.transcriber import Transcriber
from ..backend.base import OmniBackend, TurnRequest, audio_content_part
from ..config import AdapterConfig
from ..protocol import events
from ..protocol.session_model import SessionState
from ..vad.detector import TurnDetector, VadEvent, create_shared_detector
from .history import ConversationHistory
from .response_runner import ResponseOutcome, ResponseRunner

log = logging.getLogger("v3ws.session")

# 出站队列收尾哨兵
_SHUTDOWN = object()

# 原文朗读轮次的采样温度：低温最大化逐字复现率（播报不允许自由发挥）
_VERBATIM_TEMPERATURE = 0.2

# 抢占旧响应时等待其收尾的最长时间（秒）
_ABORT_GRACE_S = 5.0

# 撤销待应答轮次时等待其落地的最长时间（秒）
_PENDING_CANCEL_GRACE_S = 1.0

Sender = Callable[[Dict[str, Any]], Awaitable[None]]


class OmniSession:
    """单连接会话编排器（所有方法只在其所属事件循环内调用）"""

    # 上行音频队列上限：Java 侧按 20ms 帧投递，256 帧 ≈ 5s 缓冲，超出即丢帧保实时
    AUDIO_QUEUE_SIZE = 256

    def __init__(
        self,
        cfg: AdapterConfig,
        backend: OmniBackend,
        transcriber: Transcriber,
        state: SessionState,
        sender: Sender,
        remote: str = "",
        executor: Optional[Executor] = None,
    ) -> None:
        self._cfg = cfg
        self._backend = backend
        self._transcriber = transcriber
        self._state = state
        self._sender = sender
        self._remote = remote
        # 进程级共享的 VAD 线程池：为 None 时退化为在事件循环内直接推理
        self._executor = executor
        self._tag = f"{state.id}@{remote}" if remote else state.id

        self._history = ConversationHistory(cfg.history)
        # VAD 检测器与轮次聚合器按上行采样率固化构建；采样率被 session.update 协商改写时
        # 由 _on_session_update 调 _build_vad 整体重建（详见该方法注释）
        self._build_vad(state.input_sample_rate)

        # ── 队列与任务 ──
        self._audio_queue: asyncio.Queue = asyncio.Queue(maxsize=self.AUDIO_QUEUE_SIZE)
        self._out_queue: asyncio.Queue = asyncio.Queue()
        self._sender_task: Optional[asyncio.Task] = None
        self._audio_task: Optional[asyncio.Task] = None
        self._watchdog_task: Optional[asyncio.Task] = None
        self._pending_turn_task: Optional[asyncio.Task] = None
        self._runner_task: Optional[asyncio.Task] = None
        self._bg_tasks: Set[asyncio.Task] = set()

        # ── 轮次状态 ──
        self._runner: Optional[ResponseRunner] = None
        self._audio_epoch = 0
        self._current_item_id: Optional[str] = None
        self._tool_names: Dict[str, str] = {}

        # ── 生命周期与统计 ──
        self._closed = False
        self._finish_requested = False
        self._last_activity = time.monotonic()
        self._unknown_events: Set[str] = set()
        self._response_seq = 0
        self._utterances = 0
        self._interrupts = 0
        self._in_bytes = 0
        self._out_bytes = 0
        self._stale_frames = 0
        self._dropped_in_frames = 0

        self._handlers: Dict[str, Callable[[Dict[str, Any]], Awaitable[None]]] = {
            events.SESSION_UPDATE: self._on_session_update,
            events.AUDIO_APPEND: self._on_audio_append,
            events.AUDIO_COMMIT: self._on_audio_commit,
            events.AUDIO_CLEAR: self._on_audio_clear,
            events.ITEM_CREATE: self._on_item_create,
            events.RESPONSE_CREATE: self._on_response_create,
            events.RESPONSE_CANCEL: self._on_response_cancel,
            events.SESSION_FINISH: self._on_session_finish,
        }

    # ─────────────────────────── 对外属性 ───────────────────────────

    @property
    def session_id(self) -> str:
        return self._state.id

    @property
    def closed(self) -> bool:
        return self._closed

    @property
    def finish_requested(self) -> bool:
        """客户端已请求结束会话（服务端据此主动关闭连接）"""
        return self._finish_requested

    # ─────────────────────────── 生命周期 ───────────────────────────

    async def start(self) -> None:
        """启动常驻协程并下发 ``session.created``

        SDK 在 ``OmniRealtimeConversation.onMessage`` 中会从 ``session.created`` 读取
        ``session.id``，缺失将抛 NPE 并中断 WebSocket 读线程，故必须首个下发。
        """
        self._sender_task = asyncio.create_task(self._sender_loop(), name=f"v3ws-send-{self._state.id}")
        self._audio_task = asyncio.create_task(self._audio_pump(), name=f"v3ws-audio-{self._state.id}")
        self._watchdog_task = asyncio.create_task(self._watchdog(), name=f"v3ws-idle-{self._state.id}")
        self._emit(events.session_created(self._state.to_dict()))
        log.info(
            "[v3ws] %s 会话已建立: model=%s→%s, backend=%s, vad=%s, asr=%s, 采样率=%d/%dHz",
            self._tag, self._state.model, self._state.resolved_model, self._backend.name,
            self._detector.name, self._transcriber.name,
            self._state.input_sample_rate, self._state.output_sample_rate,
        )

    async def handle_event(self, raw: Dict[str, Any]) -> None:
        """处理一条客户端 JSON 报文（由服务端读循环串行调用）"""
        self._last_activity = time.monotonic()
        event_type = raw.get("type")
        if not isinstance(event_type, str) or not event_type:
            log.debug("[v3ws] %s 忽略缺少 type 的报文", self._tag)
            return
        handler = self._handlers.get(event_type)
        if handler is None:
            if event_type not in self._unknown_events:
                self._unknown_events.add(event_type)
                log.warning("[v3ws] %s 收到未支持的客户端事件, 已忽略(同类不再重复告警): %s", self._tag, event_type)
            return
        try:
            await handler(raw)
        except Exception as exc:  # noqa: BLE001 - 单个事件异常不得中断整通电话
            log.error("[v3ws] %s 处理事件 %s 异常: %s", self._tag, event_type, exc)

    async def close(self, reason: str = "") -> None:
        """关闭会话：中止生成 → 回收协程 → 冲刷剩余事件（幂等）"""
        if self._closed:
            return
        self._closed = True
        log.info(
            "[v3ws] %s 会话结束(%s): 响应=%d轮, 用户句=%d, 打断=%d, 上行≈%dms, 下行≈%dms, "
            "过期音频帧=%d, 丢弃上行帧=%d, 历史驻留音频=%d字节",
            self._tag, reason or "正常", self._response_seq, self._utterances, self._interrupts,
            int(audio_util.bytes_to_ms(self._in_bytes, self._state.input_sample_rate)),
            int(audio_util.bytes_to_ms(self._out_bytes, self._state.output_sample_rate)),
            self._stale_frames, self._dropped_in_frames, self._history.audio_bytes(),
        )
        if self._runner is not None:
            self._runner.cancel("连接关闭")

        pending = self._pending_turn_task
        self._pending_turn_task = None
        victims = [pending, self._runner_task, self._audio_task, self._watchdog_task, *self._bg_tasks]
        tasks = [t for t in victims if t is not None and not t.done()]
        for task in tasks:
            task.cancel()
        if tasks:
            await asyncio.gather(*tasks, return_exceptions=True)
        self._turn.close()

        # 连接尚未关闭，尽力把已排队的收尾事件冲刷给客户端
        if self._sender_task is not None and not self._sender_task.done():
            self._out_queue.put_nowait(_SHUTDOWN)
            await asyncio.wait({self._sender_task}, timeout=2.0)
            if not self._sender_task.done():
                log.warning("[v3ws] %s 出站队列 2s 内未冲刷完毕, 强制结束", self._tag)
                self._sender_task.cancel()
                with contextlib.suppress(asyncio.CancelledError, Exception):
                    await self._sender_task

    # ─────────────────────────── 出站 ───────────────────────────

    def _emit(self, event: Dict[str, Any], epoch: Optional[int] = None) -> None:
        """投递一个服务端事件；``epoch`` 非空表示音频分片，纪元过期即丢弃"""
        if self._closed:
            return
        if epoch is not None and epoch != self._audio_epoch:
            self._stale_frames += 1
            return
        self._out_queue.put_nowait((event, epoch))

    async def _sender_loop(self) -> None:
        while True:
            item = await self._out_queue.get()
            if item is _SHUTDOWN:
                return
            event, epoch = item
            if epoch is not None and epoch != self._audio_epoch:
                self._stale_frames += 1
                continue
            if event.get("type") == events.RESPONSE_AUDIO_DELTA:
                delta = event.get("delta")
                self._out_bytes += (len(delta) * 3 // 4) if isinstance(delta, str) else 0
            try:
                await self._sender(event)
            except Exception as exc:  # noqa: BLE001 - 写失败意味着连接已不可用
                log.warning("[v3ws] %s 事件下发失败, 出站协程退出: type=%s, err=%s",
                            self._tag, event.get("type"), exc)
                return

    def _bump_epoch(self) -> int:
        """抬升音频纪元：此前排队但尚未下发的下行音频全部作废（打断即时静音的关键）"""
        self._audio_epoch += 1
        return self._audio_epoch

    def _spawn(self, coro: Coroutine[Any, Any, Any], name: str) -> None:
        """派生后台任务并纳入关闭清理（异常由协程自身兜底，不会外泄）"""
        task = asyncio.create_task(coro, name=name)
        self._bg_tasks.add(task)
        task.add_done_callback(self._bg_tasks.discard)

    # ─────────────────────────── 上行音频与 VAD ───────────────────────────

    def _build_vad(self, sample_rate: int) -> None:
        """按给定上行采样率构建（或重建）VAD 检测器与轮次聚合器。

        检测器窗口大小与 TurnDetector 的静音/最短语音/时长换算全部按采样率**固化**，故上行采样率
        一旦被 session.update 协商改写（电话话路 Omni 系列声明 8000），必须整体重建；否则 8kHz 上行
        被当 16kHz 处理 → 用户语音变速变调送入模型/ASR、VAD 时间轴压缩一半。检测器实例进程内按
        (provider, 采样率) 共享，重建只切换缓存引用、不重复加载模型。
        """
        self._detector = create_shared_detector(
            sample_rate=sample_rate,
            provider=self._cfg.vad.provider,
            threshold=self._state.turn_detection.threshold,
            device=self._cfg.vad.device,
            energy_threshold=self._cfg.vad.energy_threshold,
        )
        self._turn = TurnDetector(
            self._detector,
            sample_rate,
            self._state.turn_detection,
            min_speech_ms=self._cfg.vad.min_speech_ms,
            max_utterance_ms=self._cfg.vad.max_utterance_ms,
            barge_in_min_speech_ms=self._cfg.vad.barge_in_min_speech_ms,
        )

    async def _audio_pump(self) -> None:
        """上行音频泵：VAD 推理放线程池执行，避免阻塞事件循环；单泵顺序投喂保证时序正确"""
        loop = asyncio.get_event_loop()
        while True:
            pcm = await self._audio_queue.get()
            try:
                vad_events: List[VadEvent] = await loop.run_in_executor(self._executor, self._turn.feed, pcm)
            except Exception as exc:  # noqa: BLE001 - VAD 异常不得中断通话
                log.warning("[v3ws] %s VAD 处理异常, 已跳过该帧: %s", self._tag, exc)
                continue
            for vad_event in vad_events:
                if vad_event.kind == "start":
                    self._handle_speech_started(vad_event.at_ms)
                else:
                    self._handle_speech_stopped(vad_event)

    def _handle_speech_started(self, at_ms: int) -> None:
        self._current_item_id = events.new_item_id()
        self._emit(events.speech_started(self._current_item_id, at_ms))
        runner = self._runner
        if runner is None:
            return
        if not self._state.turn_detection.interrupt_response:
            log.debug("[v3ws] %s 客户端关闭 interrupt_response, 不打断当前响应", self._tag)
            return
        # 打断：先作废已排队音频实现即时静音，再中止生成让推理侧尽早释放算力
        self._bump_epoch()
        runner.cancel("用户开始说话")
        self._interrupts += 1
        # 注意：at_ms 是 VAD 时间轴上用户开口的位置（从会话开始累计），不是已下发音频量
        log.info("[v3ws] %s 用户打断, 已中止响应: respId=%s, 开口位置≈%dms",
                 self._tag, runner.response_id, at_ms)

    def _handle_speech_stopped(self, vad_event: VadEvent) -> None:
        item_id = self._current_item_id or events.new_item_id()
        self._current_item_id = None
        self._emit(events.speech_stopped(item_id, vad_event.at_ms))
        pcm = vad_event.pcm or b""
        if not pcm:
            log.debug("[v3ws] %s 语音段为空, 跳过本轮应答", self._tag)
            return
        self._utterances += 1
        # 上一句的待应答轮次被本句取代：撤销后由本轮的 response.created 统一收敛 Java 侧状态
        self._cancel_pending_turn()
        log.info("[v3ws] %s 用户说完一句: itemId=%s, 时长≈%dms",
                 self._tag, item_id, int(audio_util.duration_ms(pcm, self._state.input_sample_rate)))
        self._pending_turn_task = asyncio.create_task(
            self._run_pending_turn(item_id, pcm), name=f"v3ws-turn-{item_id}"
        )

    def _cancel_pending_turn(self) -> None:
        task = self._pending_turn_task
        self._pending_turn_task = None
        if task is not None and not task.done():
            task.cancel()

    async def _run_pending_turn(self, item_id: str, pcm: bytes) -> None:
        """一句用户语音的完整轮次：入历史 → 转写 → 自动应答"""
        try:
            self._history.add_user_audio(self._user_audio_part(pcm))
            self._emit(events.audio_committed(item_id))
            self._emit(events.item_created(self._user_item(item_id)))
            await self._await_transcript(pcm, item_id)
            await self._start_response()
        except asyncio.CancelledError:
            log.debug("[v3ws] %s 待应答轮次已被取代: itemId=%s", self._tag, item_id)
            raise
        except Exception as exc:  # noqa: BLE001 - 兜底收敛，避免 Java 侧 autoResponsePending 悬挂
            log.error("[v3ws] %s 轮次处理失败: itemId=%s, err=%s", self._tag, item_id, exc)
            self._emit_failed_response(str(exc))
        finally:
            if self._pending_turn_task is asyncio.current_task():
                self._pending_turn_task = None

    def _user_audio_part(self, pcm: bytes) -> Dict[str, Any]:
        """构造用户音频消息片段（超限截断尾部，防止异常长录音打爆显存）"""
        limit = self._cfg.history.max_audio_bytes_per_turn
        if limit > 0 and len(pcm) > limit:
            log.warning("[v3ws] %s 单轮用户音频 %d 字节超出上限 %d, 已截断", self._tag, len(pcm), limit)
            pcm = pcm[: limit - (limit % audio_util.SAMPLE_WIDTH)]
        return audio_content_part(self._cfg.backend.audio_input_style, pcm, self._state.input_sample_rate)

    @staticmethod
    def _user_item(item_id: str) -> Dict[str, Any]:
        return {
            "id": item_id,
            "type": "message",
            "role": "user",
            "status": "completed",
            "content": [{"type": "input_audio"}],
        }

    # ─────────────────────────── ASR ───────────────────────────

    async def _await_transcript(self, pcm: bytes, item_id: str) -> str:
        """等待转写结果，最多 ``asr.pre_response_wait_ms``

        先转写再应答，是为了给 Java 侧关键字型技能拦截器（``interceptUserText``）
        抢跑取消的机会；超时则不阻塞应答，结果由回调稍后补发（Java 侧仅用于归档）。
        """
        if not pcm or self._transcriber.name == "none":
            return ""
        wait_s = max(0.0, self._cfg.asr.pre_response_wait_ms / 1000.0)
        task = asyncio.create_task(self._safe_transcribe(pcm), name=f"v3ws-asr-{item_id}")
        try:
            if wait_s > 0:
                done, _pending = await asyncio.wait({task}, timeout=wait_s)
                if not done:
                    task.add_done_callback(lambda t: self._on_late_transcript(t, item_id))
                    log.debug("[v3ws] %s 转写未在 %dms 内就绪, 先行应答, 结果稍后补发",
                              self._tag, int(wait_s * 1000))
                    return ""
        except asyncio.CancelledError:
            task.cancel()
            raise
        text = "" if task.cancelled() else (task.result() or "")
        self._deliver_transcript(item_id, text)
        return text

    async def _safe_transcribe(self, pcm: bytes) -> str:
        timeout_s = max(0.5, self._cfg.asr.timeout_ms / 1000.0)
        try:
            return await asyncio.wait_for(
                self._transcriber.transcribe(pcm, self._state.input_sample_rate), timeout=timeout_s
            )
        except asyncio.CancelledError:
            raise
        except asyncio.TimeoutError:
            log.warning("[v3ws] %s 转写超时(>%ds), 本句无转写", self._tag, int(timeout_s))
            return ""
        except Exception as exc:  # noqa: BLE001
            log.warning("[v3ws] %s 转写失败, 本句无转写: %s", self._tag, exc)
            return ""

    def _on_late_transcript(self, task: asyncio.Task, item_id: str) -> None:
        """迟到转写的回调（同步执行于事件循环内）"""
        if self._closed or task.cancelled():
            return
        exc = task.exception()
        if exc is not None:
            log.warning("[v3ws] %s 迟到转写异常: %s", self._tag, exc)
            return
        self._deliver_transcript(item_id, task.result() or "")

    def _deliver_transcript(self, item_id: str, text: str) -> None:
        if not text:
            return
        self._history.set_last_user_transcript(text)
        self._emit(events.input_transcription_completed(item_id, text))
        log.info("[v3ws] %s 用户说: %s", self._tag, text)

    # ─────────────────────────── 响应生命周期 ───────────────────────────

    async def _start_response(self, instructions: Optional[str] = None,
                              modalities: Optional[List[str]] = None) -> None:
        """启动一轮响应：解析注入意图 → 收敛上一轮 → 建请求 → 下发 ``response.created``"""
        verbatim = self._split_verbatim(instructions)
        directive = None if verbatim is not None else (instructions.strip() if instructions else "")
        if verbatim is not None or directive:
            # 显式播报/指令：抢占当前响应，确保系统播报及时独占声道
            await self._abort_active("新的播报请求抢占")
            mode = "verbatim" if verbatim is not None else "directive"
        else:
            # 工具结果续答等隐式请求：排队等待上一轮收尾，杜绝并发两轮响应
            await self._wait_idle(self._cfg.backend.timeout_s)
            mode = "conversation"

        wants_audio = self._state.wants_audio()
        if modalities:
            wants_audio = "audio" in [str(m).strip().lower() for m in modalities]

        response_id = events.new_response_id()
        item_id = events.new_item_id()
        if verbatim is not None:
            # 原文朗读：不带对话历史与工具，最小上下文确保一字不差
            messages = [
                {"role": "system", "content": self._cfg.announce.verbatim_system_prompt},
                {"role": "user", "content": verbatim},
            ]
            tools: List[Dict[str, Any]] = []
            temperature: Optional[float] = _VERBATIM_TEMPERATURE
        else:
            messages = self._history.build(self._state.instructions, directive or None)
            # 工具透传开关：禁用时请求体不落任何 tools，推理后端与 mock 均收不到工具定义
            tools = self._state.chat_tools() if self._cfg.backend.tools_enabled else []
            temperature = None

        request = TurnRequest(
            request_id=response_id,
            model=self._state.resolved_model,
            messages=messages,
            tools=tools,
            voice=self._state.voice,
            wants_audio=wants_audio,
            # 当前轮的用户消息体是音频部分，last_user_text 取不到本轮转写，需显式传递
            user_transcript=self._history.last_user_transcript(),
            temperature=temperature,
        )
        runner = ResponseRunner(
            cfg=self._cfg,
            backend=self._backend,
            request=request,
            response_id=response_id,
            item_id=item_id,
            emit=self._emit,
            audio_epoch=lambda: self._audio_epoch,
            out_rate=self._state.output_sample_rate,
        )
        self._runner = runner
        # 响应在途＝机器人正在下发/播放音频，开启打断护栏（回声只可能在此窗口窜入上行）
        self._turn.set_barge_in_guard(True)
        self._response_seq += 1
        # response.id 缺失会让 SDK 在 onMessage 中 NPE，故必须携带完整 response 对象
        self._emit(events.response_created(events.response_obj(response_id, "in_progress", [], self._state.modalities)))
        self._runner_task = asyncio.create_task(
            self._run_response(runner, item_id, mode), name=f"v3ws-resp-{response_id}"
        )
        log.info("[v3ws] %s 第 %d 轮响应开始: respId=%s, mode=%s, audio=%s, tools=%d, messages=%d",
                 self._tag, self._response_seq, response_id, mode, wants_audio, len(tools), len(messages))

    async def _run_response(self, runner: ResponseRunner, item_id: str, mode: str) -> None:
        try:
            try:
                outcome = await runner.run()
            except asyncio.CancelledError:
                # 连接关闭：不再下发任何事件，直接收尾
                raise
            except Exception as exc:  # noqa: BLE001
                log.error("[v3ws] %s 响应执行异常: respId=%s, err=%s", self._tag, runner.response_id, exc)
                outcome = ResponseOutcome(
                    response_id=runner.response_id, status=events.STATUS_FAILED, error=str(exc)
                )
            await self._finish_response(runner, outcome, item_id, mode)
        finally:
            if self._runner is runner:
                self._runner = None
                # 响应收尾（完成/被打断/失败）：关闭护栏，空闲期恢复常规灵敏度
                self._turn.set_barge_in_guard(False)
            if self._runner_task is asyncio.current_task():
                self._runner_task = None

    async def _finish_response(self, runner: ResponseRunner, outcome: ResponseOutcome,
                               item_id: str, mode: str) -> None:
        """一轮响应收尾：历史落账 + 固定顺序下发 done 事件族"""
        response_id = outcome.response_id
        status = self._effective_status(outcome)

        # ── 历史落账（被打断且一字未发时不落账，与 Java handleResponseDone 的跳过留档语义对齐）──
        if outcome.tool_calls:
            self._history.add_assistant_tool_calls(outcome.tool_calls)
            for call in outcome.tool_calls:
                self._tool_names[call.call_id] = call.name
        elif outcome.transcript.strip():
            self._history.add_assistant_text(outcome.transcript)

        # ── 事件顺序固定：audio.done → audio_transcript.done → function_call.done → response.done ──
        # Java 侧 handleBotAudioDone 需要 botAudio 才能留档，故 audio.done 必须早于 response.done
        self._emit(events.audio_done(response_id, item_id))
        transcript = outcome.transcript.strip()
        if transcript:
            self._emit(events.audio_transcript_done(response_id, item_id, transcript))
        for call in outcome.tool_calls:
            self._emit(events.function_call_args_done(
                response_id, item_id, call.call_id, call.name, call.arguments))
        if status == events.STATUS_FAILED and outcome.error:
            # 硬失败额外下发 error 事件，触发 Java 侧 onError → 会话终止，避免机器人静默卡死
            self._emit(events.error(code="backend_error", message=outcome.error, param="response.create"))
        self._emit(events.response_done(events.response_obj(
            response_id, status, self._response_output(item_id, outcome),
            self._state.modalities, None, outcome.usage, self._status_details(status, outcome, mode),
        )))
        log.info(
            "[v3ws] %s 第 %d 轮响应收尾: respId=%s, status=%s, mode=%s, 耗时=%dms, 首音频=%s, "
            "下行音频≈%dms(%d帧), 文本=%d字, 工具=%d, finish=%s",
            self._tag, self._response_seq, response_id, status, mode, outcome.elapsed_ms,
            f"{outcome.first_audio_ms}ms" if outcome.first_audio_ms >= 0 else "无",
            int(audio_util.bytes_to_ms(outcome.audio_bytes, self._state.output_sample_rate)),
            outcome.audio_chunks, len(transcript), len(outcome.tool_calls), outcome.finish_reason or "-",
        )

    @staticmethod
    def _effective_status(outcome: ResponseOutcome) -> str:
        """终态归一：触顶截断仍记为 completed

        ``finish_reason=length`` 只是回复偏长，并非用户打断；若上报为非 completed，
        Java 侧会补置 ``interrupted=true`` 并跳过后置技能评估，属于误判。
        """
        if outcome.status == events.STATUS_COMPLETED and outcome.finish_reason == "length":
            log.warning("[v3ws] 回复触达 max_tokens 上限被截断, 建议调大 backend.max_tokens")
        return outcome.status

    def _response_output(self, item_id: str, outcome: ResponseOutcome) -> List[Dict[str, Any]]:
        output: List[Dict[str, Any]] = []
        transcript = outcome.transcript.strip()
        if transcript:
            output.append({
                "id": item_id,
                "type": "message",
                "role": "assistant",
                "status": outcome.status,
                "content": [{"type": "audio", "transcript": transcript}],
            })
        for call in outcome.tool_calls:
            output.append({
                "id": events.new_item_id(),
                "type": "function_call",
                "status": "completed",
                "call_id": call.call_id,
                "name": call.name,
                "arguments": call.arguments,
            })
        return output

    @staticmethod
    def _status_details(status: str, outcome: ResponseOutcome, mode: str) -> Optional[Dict[str, Any]]:
        if status == events.STATUS_COMPLETED:
            return None
        details: Dict[str, Any] = {"type": status, "mode": mode}
        if outcome.error:
            details["reason"] = outcome.error
        return details

    def _emit_failed_response(self, reason: str) -> None:
        """兜底下发一轮空的失败响应，确保 Java 侧 autoResponsePending / responseActive 必然归位"""
        response_id = events.new_response_id()
        self._emit(events.response_created(events.response_obj(response_id, "in_progress")))
        self._emit(events.response_done(events.response_obj(
            response_id, events.STATUS_FAILED, [], self._state.modalities,
            None, None, {"type": "failed", "reason": reason},
        )))

    async def _abort_active(self, reason: str) -> None:
        """抢占式中止当前响应，并等待其把 ``response.done`` 冲刷完毕以保证事件有序"""
        runner = self._runner
        task = self._runner_task
        if runner is None or task is None or task.done():
            return
        self._bump_epoch()
        runner.cancel(reason)
        await asyncio.wait({task}, timeout=_ABORT_GRACE_S)
        if not task.done():
            log.error("[v3ws] %s 旧响应 %.0fs 内未收尾, 强制开启新一轮", self._tag, _ABORT_GRACE_S)

    async def _wait_idle(self, timeout_s: float) -> None:
        """等待当前响应自然收尾（不中止），用于工具结果续答的串行化"""
        task = self._runner_task
        if task is None or task.done():
            return
        log.debug("[v3ws] %s 上一轮响应仍在进行, 排队等待其收尾后续答", self._tag)
        await asyncio.wait({task}, timeout=max(1.0, timeout_s))

    def _split_verbatim(self, instructions: Optional[str]) -> Optional[str]:
        """识别 Java 侧 ``speakText`` 的固定前缀，命中则返回待原文朗读的文本"""
        if not instructions:
            return None
        text = instructions.strip()
        for prefix in self._cfg.announce.verbatim_prefixes:
            if prefix and text.startswith(prefix):
                payload = text[len(prefix):].strip()
                return payload or None
        return None

    # ─────────────────────────── 客户端事件处理 ───────────────────────────

    async def _on_session_update(self, raw: Dict[str, Any]) -> None:
        session = raw.get("session")
        session = session if isinstance(session, dict) else {}
        prev_in_rate = self._state.input_sample_rate
        self._state.merge(session, self._cfg.model)
        if self._state.input_sample_rate != prev_in_rate:
            # 上行采样率被协商改写：VAD 窗口/静音/时长换算按率固化，必须整体重建（详见 _build_vad）。
            # session.update 先于任何上行音频到达（Java 收到 session.updated 才开始送音频），重建无竞态。
            self._build_vad(self._state.input_sample_rate)
        self._turn.update_params(self._state.turn_detection)
        transcription = session.get("input_audio_transcription")
        if isinstance(transcription, dict) and transcription.get("model"):
            log.info("[v3ws] %s 客户端请求转写模型=%s, 实际由适配层 asr.provider=%s 提供",
                     self._tag, transcription.get("model"), self._transcriber.name)
        # session.updated 必须回执：Java 侧据此触发 onSessionConfigured(24000) 才会开始对话
        self._emit(events.session_updated(self._state.to_dict()))
        log.info("[v3ws] %s 会话配置生效: model=%s→%s, voice=%s, tools=%d, vad=%s",
                 self._tag, self._state.model, self._state.resolved_model, self._state.voice,
                 len(self._state.tools), self._state.turn_detection.to_dict())

    async def _on_audio_append(self, raw: Dict[str, Any]) -> None:
        # SDK 上行音频字段名为 audio（OmniRealtimeConstants.PROTOCOL_AUDIO），
        # OpenAI Realtime 风格客户端用 delta，两者都接受
        payload = raw.get("audio")
        if not isinstance(payload, str) or not payload:
            payload = raw.get("delta")
        pcm = audio_util.b64_decode(payload if isinstance(payload, str) else None)
        if not pcm:
            return
        self._in_bytes += len(pcm)
        try:
            self._audio_queue.put_nowait(pcm)
        except asyncio.QueueFull:
            self._dropped_in_frames += 1
            log.warning("[v3ws] %s 上行音频积压, 丢弃 %d 字节(累计 %d 帧), 请检查 VAD 耗时或降低并发",
                        self._tag, len(pcm), self._dropped_in_frames)

    async def _on_audio_commit(self, raw: Dict[str, Any]) -> None:
        # server_vad 模式下轮次提交由 VAD 自动完成，客户端无需手动 commit
        log.debug("[v3ws] %s 收到 input_audio_buffer.commit, server_vad 模式下轮次已自动提交", self._tag)

    async def _on_audio_clear(self, raw: Dict[str, Any]) -> None:
        drained = 0
        while not self._audio_queue.empty():
            self._audio_queue.get_nowait()
            drained += 1
        self._turn.reset()
        self._current_item_id = None
        log.info("[v3ws] %s 已清空上行音频缓冲: 丢弃 %d 帧, VAD 轮次复位", self._tag, drained)

    async def _on_item_create(self, raw: Dict[str, Any]) -> None:
        item = raw.get("item")
        if not isinstance(item, dict):
            log.debug("[v3ws] %s conversation.item.create 缺少 item, 已忽略", self._tag)
            return
        item_type = str(item.get("type") or "message")
        if item_type == "function_call_output":
            call_id = str(item.get("call_id") or "")
            if not call_id:
                log.warning("[v3ws] %s function_call_output 缺少 call_id, 已忽略", self._tag)
                return
            output = item.get("output")
            output_text = output if isinstance(output, str) else json.dumps(output, ensure_ascii=False)
            name = self._tool_names.get(call_id)
            self._history.add_tool_result(call_id, output_text, name)
            log.info("[v3ws] %s 工具结果已入历史: name=%s, callId=%s, 输出=%d字",
                     self._tag, name or "-", call_id, len(output_text))
        else:
            text = _extract_text(item.get("content"))
            if text:
                self._history.add_user_text(text)
                log.info("[v3ws] %s 客户端注入文本已入历史: %d字", self._tag, len(text))
        self._emit(events.item_created(item))

    async def _on_response_create(self, raw: Dict[str, Any]) -> None:
        response = raw.get("response")
        response = response if isinstance(response, dict) else {}
        instructions = response.get("instructions")
        modalities = response.get("modalities")
        # 派生后台任务：_wait_idle/_abort_active 可能阻塞数秒，
        # 若占用读循环将导致期间的 response.cancel 无法被及时处理
        self._spawn(
            self._guarded_start(
                instructions if isinstance(instructions, str) else None,
                [str(m) for m in modalities] if isinstance(modalities, list) else None,
            ),
            f"v3ws-create-{self._state.id}",
        )

    async def _guarded_start(self, instructions: Optional[str], modalities: Optional[List[str]]) -> None:
        try:
            await self._start_response(instructions, modalities)
        except asyncio.CancelledError:
            raise
        except Exception as exc:  # noqa: BLE001 - 兜底收敛 Java 侧状态机
            log.error("[v3ws] %s 启动响应失败: %s", self._tag, exc)
            self._emit_failed_response(str(exc))

    async def _on_response_cancel(self, raw: Dict[str, Any]) -> None:
        pending = self._pending_turn_task
        if pending is not None and not pending.done():
            self._cancel_pending_turn()
            # 等待撤销落地：期间待应答轮次可能已创建出响应，需按最新状态重新判定
            await asyncio.wait({pending}, timeout=_PENDING_CANCEL_GRACE_S)
        runner = self._runner
        if runner is not None:
            self._bump_epoch()
            runner.cancel("客户端 response.cancel")
            log.info("[v3ws] %s 已受理 response.cancel: respId=%s", self._tag, runner.response_id)
            return
        # 无活跃响应：必须回 param=response.cancel / code=invalid_value 的良性错误，
        # Java 侧 isBenignCancelError 据此清除 cancelInFlight 并冲刷暂缓注入
        self._emit(events.benign_cancel_error())
        log.debug("[v3ws] %s response.cancel 时无活跃响应, 已回良性错误", self._tag)

    async def _on_session_finish(self, raw: Dict[str, Any]) -> None:
        log.info("[v3ws] %s 客户端请求结束会话", self._tag)
        self._finish_requested = True
        self._emit(events.session_finished())

    # ─────────────────────────── 空闲回收 ───────────────────────────

    async def _watchdog(self) -> None:
        timeout_s = self._cfg.server.session_idle_timeout_s
        if timeout_s <= 0:
            return
        tick = min(5.0, max(1.0, timeout_s / 4))
        while True:
            await asyncio.sleep(tick)
            if self._closed:
                return
            idle_s = time.monotonic() - self._last_activity
            if idle_s > timeout_s:
                log.warning("[v3ws] %s 空闲 %.0fs 超过阈值 %.0fs, 回收僵死连接", self._tag, idle_s, timeout_s)
                await self.close("空闲超时")
                return


def _extract_text(content: Any) -> str:
    """从 ``conversation.item.create`` 的 content 中抽取纯文本"""
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        parts: List[str] = []
        for part in content:
            if isinstance(part, dict):
                text = part.get("text")
                if isinstance(text, str) and text:
                    parts.append(text)
        return "\n".join(parts)
    return ""
