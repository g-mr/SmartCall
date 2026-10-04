"""单轮响应执行器：消费后端流式产出，转换为协议增量事件。

职责边界：

* **本模块**只做「后端块 → ``response.*.delta`` 增量事件」的转换、下行节流与中止判定；
* **会话层**负责 ``response.created`` / ``response.done`` / ``*.done`` 等生命周期事件与历史落账，
  以保证打断、工具调用续答等状态迁移只有一处写点。

打断（Barge-in）实现：``cancel()`` 置停止标志后，生产者任务被取消，
``CancelledError`` 会顺着 ``async for`` 展开进后端异步生成器内部，
使 httpx 流上下文退出、推理服务感知客户端断开并立即中止生成。
"""

from __future__ import annotations

import asyncio
import contextlib
import logging
import time
from dataclasses import dataclass, field
from typing import Any, Callable, Dict, List, Optional

from .. import audio as audio_util
from ..backend.base import KIND_AUDIO, KIND_FINISH, KIND_TEXT, KIND_TOOL_ARGS, KIND_USAGE, OmniBackend, TurnRequest
from ..config import AdapterConfig
from ..protocol import events
from .history import ToolCallRecord

log = logging.getLogger("v3ws.response")

# 生产者 → 消费者队列哨兵
_STREAM_END = object()

# 队列取数轮询间隔（秒）：决定打断生效的最大延迟
_POLL_INTERVAL = 0.02


@dataclass
class ResponseOutcome:
    """一轮响应的最终结果（会话层据此下发 done 事件与落账历史）"""

    response_id: str
    status: str = events.STATUS_COMPLETED
    transcript: str = ""
    tool_calls: List[ToolCallRecord] = field(default_factory=list)
    audio_bytes: int = 0
    audio_chunks: int = 0
    # ── 音频诊断（临时排查偶发音频异常用）──
    resample_chunks: int = 0    # 本轮触发重采样的音频块数（>0 即意味着后端采样率与协议不一致）
    resample_src_rates: set = field(default_factory=set)  # 出现过的后端采样率集合
    usage: Optional[Dict[str, Any]] = None
    finish_reason: Optional[str] = None
    error: Optional[str] = None
    elapsed_ms: int = 0
    first_audio_ms: int = -1

    @property
    def has_audio(self) -> bool:
        return self.audio_bytes > 0

    @property
    def is_tool_turn(self) -> bool:
        return bool(self.tool_calls)


class ResponseRunner:
    """一轮响应的流式执行器（单连接内同一时刻至多一个活跃实例）"""

    def __init__(
        self,
        cfg: AdapterConfig,
        backend: OmniBackend,
        request: TurnRequest,
        response_id: str,
        item_id: str,
        emit: Callable[[Dict[str, Any], Optional[int]], None],
        audio_epoch: Callable[[], int],
        out_rate: Optional[int] = None,
    ) -> None:
        self._cfg = cfg
        self._backend = backend
        self._request = request
        self._response_id = response_id
        self._item_id = item_id
        # 同步回调：会话层的 _emit 只往无界出站队列 put_nowait，本身不阻塞。
        # 误写成 await 会得到 "object NoneType can't be used in 'await' expression"
        self._emit = emit
        self._audio_epoch = audio_epoch

        # 下行目标采样率：优先用会话按 Java session.update 协商出的 output_sample_rate
        # （电话直连话路为 8000，Omni V3 话路为 24000），缺省回退全局配置。后端音频块携带的
        # 是上游真实源采样率（如 24000），与此目标不一致时 _consume 会重采样对齐，杜绝“厚重且缓慢”。
        self._out_rate = out_rate or cfg.model.output_sample_rate
        self._chunk_bytes = max(audio_util.SAMPLE_WIDTH, audio_util.bytes_for_ms(cfg.output.delta_chunk_ms, self._out_rate))
        self._stall_timeout = max(5.0, cfg.backend.timeout_s)
        self._stop = asyncio.Event()
        self._stop_reason = ""
        self._tool_acc: Dict[int, Dict[str, str]] = {}
        self._warned_resample = False

    @property
    def response_id(self) -> str:
        return self._response_id

    def cancel(self, reason: str) -> None:
        """请求中止本轮生成（幂等）"""
        if not self._stop.is_set():
            self._stop_reason = reason
            self._stop.set()
            log.debug("[v3ws] 响应中止请求: respId=%s, reason=%s", self._response_id, reason)

    @property
    def cancelled(self) -> bool:
        return self._stop.is_set()

    # ─────────────────────────── 主流程 ───────────────────────────

    async def run(self) -> ResponseOutcome:
        outcome = ResponseOutcome(response_id=self._response_id)
        started = time.perf_counter()
        queue: asyncio.Queue = asyncio.Queue()
        producer = asyncio.create_task(self._pump(queue), name=f"v3ws-gen-{self._response_id}")
        last_chunk_at = time.perf_counter()
        try:
            while True:
                if self._stop.is_set():
                    outcome.status = events.STATUS_CANCELLED
                    log.info("[v3ws] 本轮响应已中止: respId=%s, reason=%s, 已下发音频=%d字节",
                             self._response_id, self._stop_reason, outcome.audio_bytes)
                    break
                try:
                    item = await asyncio.wait_for(queue.get(), timeout=_POLL_INTERVAL)
                except asyncio.TimeoutError:
                    if time.perf_counter() - last_chunk_at > self._stall_timeout:
                        outcome.status = events.STATUS_FAILED
                        outcome.error = f"推理服务超过 {self._stall_timeout:.0f}s 未产出任何增量"
                        log.error("[v3ws] %s, respId=%s", outcome.error, self._response_id)
                        break
                    continue
                last_chunk_at = time.perf_counter()
                if item is _STREAM_END:
                    break
                if isinstance(item, BaseException):
                    outcome.status = events.STATUS_FAILED
                    outcome.error = str(item)
                    log.error("[v3ws] 后端生成失败: respId=%s, err=%s", self._response_id, item)
                    break
                aborted = await self._consume(item, outcome, started)
                if aborted:
                    outcome.status = events.STATUS_CANCELLED
                    break
        except asyncio.CancelledError:
            # 连接级取消（客户端断开）：无需再下发任何事件，直接向上抛出让任务干净收尾
            raise
        finally:
            producer.cancel()
            with contextlib.suppress(asyncio.CancelledError, Exception):
                await producer
        outcome.tool_calls = self._collect_tool_calls()
        outcome.elapsed_ms = int((time.perf_counter() - started) * 1000)
        # ── 诊断：本轮重采样全景（与 openai_http 的「轮次音频全景」日志对齐 reqId/respId 一起看）──
        #   resample_chunks >0 意味着后端回音频的采样率与协议约定的 24kHz 不一致；
        #   若集合中同时存在多个 rate（例如 {22050, 24000}），则同一轮内部分块重采样、
        #   部分块不重采样，拼接后听感忽快忽慢/音调异常。
        if outcome.resample_chunks:
            log.info(
                "[v3ws][diag] 本轮重采样: respId=%s, 重采样块=%d/%d, 后端采样率集合=%s, 目标=%dHz",
                self._response_id, outcome.resample_chunks, outcome.audio_chunks,
                sorted(outcome.resample_src_rates), self._out_rate,
            )
        return outcome

    async def _pump(self, queue: asyncio.Queue) -> None:
        """生产者：把后端流推入队列；被取消时 CancelledError 会展开进后端生成器内部"""
        try:
            async for chunk in self._backend.stream_turn(self._request):
                await queue.put(chunk)
            await queue.put(_STREAM_END)
        except asyncio.CancelledError:
            raise
        except Exception as exc:  # noqa: BLE001 - 后端异常统一转交消费者判定终态
            await queue.put(exc)

    # ─────────────────────────── 增量处理 ───────────────────────────

    async def _consume(self, chunk, outcome: ResponseOutcome, started: float) -> bool:  # noqa: ANN001
        """处理一个后端增量块，返回 True 表示本轮已被中止"""
        if chunk.kind == KIND_TEXT:
            outcome.transcript += chunk.text
            self._emit(
                events.audio_transcript_delta(self._response_id, self._item_id, chunk.text),
                None,
            )
        elif chunk.kind == KIND_AUDIO:
            pcm = chunk.audio
            rate = chunk.sample_rate or self._out_rate
            if rate != self._out_rate:
                if not self._warned_resample:
                    self._warned_resample = True
                    log.warning("[v3ws] 后端音频采样率(%dHz)与协议约定(%dHz)不一致, 已启用重采样; 请核对推理服务配置",
                                rate, self._out_rate)
                # 诊断：计数与采集后端采样率集合，轮末一次性 INFO 输出，避免逐帧刷屏
                outcome.resample_chunks += 1
                outcome.resample_src_rates.add(rate)
                pcm = audio_util.resample(pcm, rate, self._out_rate)
            if outcome.first_audio_ms < 0:
                outcome.first_audio_ms = int((time.perf_counter() - started) * 1000)
            if not await self._emit_audio(pcm, outcome):
                return True
        elif chunk.kind == KIND_TOOL_ARGS:
            self._accumulate_tool(chunk)
            if chunk.arguments_delta:
                self._emit(
                    events.function_call_args_delta(
                        self._response_id, self._item_id, chunk.call_id or f"call_{chunk.tool_index}", chunk.arguments_delta
                    ),
                    None,
                )
        elif chunk.kind == KIND_USAGE:
            outcome.usage = chunk.usage
        elif chunk.kind == KIND_FINISH:
            outcome.finish_reason = chunk.finish_reason
        return self._stop.is_set()

    async def _emit_audio(self, pcm: bytes, outcome: ResponseOutcome) -> bool:
        """下行音频：节流后按固定分片下发；返回 False 表示已被中止"""
        if not pcm:
            return True
        epoch = self._audio_epoch()
        if not await self._throttle(pcm, outcome):
            return False
        for piece in audio_util.iter_chunks(pcm, self._chunk_bytes):
            if self._stop.is_set():
                return False
            outcome.audio_bytes += len(piece)
            outcome.audio_chunks += 1
            self._emit(events.audio_delta(self._response_id, self._item_id, audio_util.b64_encode(piece)), epoch)
        return True

    async def _throttle(self, pcm: bytes, outcome: ResponseOutcome) -> bool:
        """近似实时节流：领先播放时钟超过 max_lead_ms 时等待，避免一次性灌满 Java AudioPacer

        返回 False 表示等待期间收到中止请求。
        """
        out_cfg = self._cfg.output
        if not out_cfg.pacing_enabled:
            # 仍让出一次事件循环：否则整段音频会在一个步长内同步灌完，
            # 出站协程与中止标志都得不到调度机会，打断会退化为“整段发完才生效”
            await asyncio.sleep(0)
            return True
        if outcome.audio_bytes == 0:
            # 首包不节流：首音频延迟直接决定用户体感
            self._pace_started_at = time.perf_counter()
            return True
        elapsed_ms = (time.perf_counter() - getattr(self, "_pace_started_at", time.perf_counter())) * 1000.0
        sent_ms = audio_util.bytes_to_ms(outcome.audio_bytes, self._out_rate)
        lead_ms = sent_ms - elapsed_ms
        if lead_ms <= out_cfg.pacing_max_lead_ms:
            return True
        return await self._sleep_abortable((lead_ms - out_cfg.pacing_max_lead_ms) / 1000.0)

    async def _sleep_abortable(self, seconds: float) -> bool:
        """可被中止打断的休眠：返回 False 表示期间收到中止请求"""
        deadline = time.perf_counter() + max(0.0, seconds)
        while True:
            if self._stop.is_set():
                return False
            remaining = deadline - time.perf_counter()
            if remaining <= 0:
                return True
            await asyncio.sleep(min(remaining, _POLL_INTERVAL * 2))

    # ─────────────────────────── 工具调用聚合 ───────────────────────────

    def _accumulate_tool(self, chunk) -> None:  # noqa: ANN001
        acc = self._tool_acc.setdefault(chunk.tool_index, {"call_id": "", "name": "", "arguments": ""})
        if chunk.call_id:
            acc["call_id"] = chunk.call_id
        if chunk.name:
            acc["name"] = chunk.name
        if chunk.arguments_delta:
            acc["arguments"] += chunk.arguments_delta

    def _collect_tool_calls(self) -> List[ToolCallRecord]:
        calls: List[ToolCallRecord] = []
        for index in sorted(self._tool_acc):
            acc = self._tool_acc[index]
            name = acc["name"]
            if not name:
                continue
            call_id = acc["call_id"] or f"call_{self._response_id}_{index}"
            arguments = acc["arguments"] or "{}"
            calls.append(ToolCallRecord(call_id=call_id, name=name, arguments=arguments))
        return calls
