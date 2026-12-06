"""Java owner 控制通道客户端（customize WSS v1，§6.3）。

Java 是服务端、Python 是客户端，连**单一 Nginx WSS 地址**（``config.CONTROL_WS_URL``，
不感知 owner 实例）。**签名密钥是 Java 部署属性、不下发 Python**：Python 只把 Java
经 dispatch metadata 下发的 bootstrap 令牌、以及连接期内收到的 reconnect 令牌原样
回呈（``Authorization`` 头，URL 不携带），从不自签、不自刷新——与
``common.aliyun_token.StaticTokenManager`` 同一"只回呈"原则（§6.3 L401-402）。

握手 10s／心跳 20s／重连总窗口 30s／最多 3 次是**两端必须一致的协议常量**
（§6.3 L403），故在此固定为模块常量、不做成单侧 env（避免只改一端造成漂移）。

可靠性（§6.3 L405）：单 WS 写入串行化（唯一 writer 任务）、控制优先于媒体；每帧
限长；有界发送队列 + socket 写超时；完全拥塞即关闭连接进入恢复，不无限堆积。

PCM（§6.4）：音频段先发 JSON descriptor（``audio.start``），再发二进制帧（16 字节
大端头 streamId/chunkSeq/payloadLength + payload，单帧 ≤16KiB），段尾 ``audio.end``。

**控制帧会超越未写出的 PCM**（控制优先级更高，且 TCP 上已发出的字节无法被后来的
控制消息追回，§6.3 L405），故段尾对账前必须 :meth:`JavaChannel.flush` 排空队列，
否则 ``audio.end`` 声明的块数／字节数必然大于 Java 实收，归档被如实判为缺口。
"""

from __future__ import annotations

import asyncio
import itertools
import json
import ssl
import time
import uuid
from collections import defaultdict
from typing import Any, Awaitable, Callable, NamedTuple, Protocol

import aiohttp
import certifi

from . import config
from .control_protocol import (
    MAX_CONTROL_BYTES,
    MAX_PCM_BYTES,
    encode_pcm_frame,
    parse_control_message,
)
from .logging_utils import logger
from .session_contract import ContractViolation

# ---- 协议常量（两端必须一致，§6.3 L403；不做成单侧 env） ----
HANDSHAKE_TIMEOUT_S = 10.0     # 建连握手超时
HEARTBEAT_INTERVAL_S = 20.0    # WS ping 间隔（aiohttp 内建心跳）
RECONNECT_WINDOW_S = 30.0      # 单次断线的重连总窗口
MAX_RECONNECT_ATTEMPTS = 3     # 窗口内最多重连次数
_WRITE_TIMEOUT_S = 5.0         # 单帧 socket 写超时
_QUEUE_MAX = 1024              # 有界发送队列（控制＋媒体共用，满即拥塞）
_FLUSH_TIMEOUT_S = 2.0         # 归档收尾排空宽限（§6.4 L414：到期按 incomplete 保存，不伪造 PCM）
_TERMINAL_CLOSE_REASONS = frozenset({
    "superseded", "epoch_superseded", "agent_replaced", "session_released",
    "owner_close", "session_terminated", "startup_failed",
})

#: 发送优先级：数字越小越先发（控制优先于媒体，§6.3 L405）。
_PRIO_CONTROL = 0
_PRIO_MEDIA = 1


class ControlChannelError(RuntimeError):
    """控制通道错误基类。"""


class ChannelClosed(ControlChannelError):
    """通道已终结（主动关闭或重连耗尽），不再可用。"""


class Congestion(ControlChannelError):
    """发送队列满、连接完全拥塞；已触发关闭进入恢复。"""


def chunk_pcm(pcm: bytes) -> list[bytes]:
    """把一段 s16le PCM 切成 ≤``MAX_PCM_BYTES`` 的偶数字节块（不切碎 16bit 采样）。

    ``MAX_PCM_BYTES`` 为偶数（16KiB），输入为偶长度时各块均为偶长度，满足
    :func:`encode_pcm_frame` 的帧约束。
    """
    if not pcm:
        return []
    step = MAX_PCM_BYTES - (MAX_PCM_BYTES % 2)
    return [pcm[i:i + step] for i in range(0, len(pcm), step)]


# --------------------------------------------------------------------- 传输抽象（可注入，便于纯逻辑测试）
class _RecvMsg(NamedTuple):
    kind: str  # "text" | "binary" | "close"
    data: Any


class _WsTransport(Protocol):
    async def send_str(self, data: str) -> None: ...
    async def send_bytes(self, data: bytes) -> None: ...
    async def receive(self) -> _RecvMsg: ...
    async def close(self) -> None: ...


class _AiohttpTransport:
    """aiohttp ``ClientWebSocketResponse`` 的传输适配器。"""

    def __init__(self, session: aiohttp.ClientSession, ws: aiohttp.ClientWebSocketResponse) -> None:
        self._session = session
        self._ws = ws

    async def send_str(self, data: str) -> None:
        await self._ws.send_str(data)

    async def send_bytes(self, data: bytes) -> None:
        await self._ws.send_bytes(data)

    async def receive(self) -> _RecvMsg:
        msg = await self._ws.receive()
        if msg.type == aiohttp.WSMsgType.TEXT:
            return _RecvMsg("text", msg.data)
        if msg.type == aiohttp.WSMsgType.BINARY:
            return _RecvMsg("binary", msg.data)
        if msg.type == aiohttp.WSMsgType.CLOSE:
            return _RecvMsg("close", msg.extra)  # Java 的显式关闭原因随 close 帧返回
        return _RecvMsg("close", None)

    async def close(self) -> None:
        try:
            await self._ws.close()
        finally:
            await self._session.close()


async def _default_connect(ws_url: str, token: str) -> _WsTransport:
    """用 aiohttp 建 WSS 连接：Authorization 头回呈令牌，握手限 ``HANDSHAKE_TIMEOUT_S``。"""
    ssl_ctx = ssl.create_default_context(cafile=certifi.where())
    session = aiohttp.ClientSession(connector=aiohttp.TCPConnector(ssl=ssl_ctx))
    try:
        ws = await asyncio.wait_for(
            session.ws_connect(
                ws_url,
                headers={"Authorization": f"Bearer {token}"},
                heartbeat=HEARTBEAT_INTERVAL_S,
                max_msg_size=MAX_CONTROL_BYTES,
            ),
            HANDSHAKE_TIMEOUT_S,
        )
    except BaseException:
        await session.close()
        raise
    return _AiohttpTransport(session, ws)


Handler = Callable[[Any], None]
ConnectFn = Callable[[str, str], Awaitable[_WsTransport]]


class JavaChannel:
    """到 Java owner 的控制通道：收发 v1 控制消息、上报 PCM、关联请求、有界重连。

    只回呈 Java 签发的令牌、从不自签；epoch 每次（重）连自增、up_seq 每连重置（重置前留存为
    :attr:`prev_up_seq`，供 ``session.resync`` 的 ``upSeq`` 做水位对账，§6.3 L404）；
    generation 由 ``cmd.resume`` 推进。所有需要清理的后台任务在 :meth:`aclose`
    统一取消，挂起的关联 Future 置异常，不遗留悬挂等待。
    """

    def __init__(
        self,
        *,
        session_id: str,
        bootstrap_token: str,
        ws_url: str | None = None,
        connect_fn: ConnectFn = _default_connect,
    ) -> None:
        if not bootstrap_token:
            raise ControlChannelError("缺少 bootstrap 令牌（应由 Java 经 dispatch metadata 下发）")
        self._session_id = session_id
        self._ws_url = ws_url if ws_url is not None else config.CONTROL_WS_URL
        self._connect_fn = connect_fn
        # 重连时回呈的最新令牌：初始为 bootstrap，收到 session.token/resync 后刷新
        self._reconnect_token = bootstrap_token
        self._generation = 1
        self._hello_generation = 1
        self._epoch = 0
        self._up_seq = 0
        self._down_seq = 0
        # 上一个 epoch 实发到的上行序号（重连时留存）：resync.upSeq 的对账基准
        self._prev_up_seq = 0
        self._handlers: dict[str, list[Handler]] = defaultdict(list)
        self._pending: dict[tuple, asyncio.Future] = {}
        self._q: asyncio.PriorityQueue = asyncio.PriorityQueue(maxsize=_QUEUE_MAX)
        self._q_seq = itertools.count()
        self._transport: _WsTransport | None = None
        self._transport_close_tasks: set[asyncio.Task[None]] = set()
        self._run_task: asyncio.Task | None = None
        self._closed = False
        self._connected = asyncio.Event()
        self._on_terminal: Callable[[], Awaitable[None]] | None = None

    def on_terminal(self, callback: Callable[[], Awaitable[None]]) -> None:
        self._on_terminal = callback

    # ---- 只读状态 ----
    @property
    def session_id(self) -> str:
        return self._session_id

    @property
    def generation(self) -> int:
        return self._generation

    @property
    def epoch(self) -> int:
        return self._epoch

    @property
    def down_seq(self) -> int:
        return self._down_seq

    @property
    def prev_up_seq(self) -> int:
        """上一个 epoch 实发到的上行序号（与 ``session.resync`` 的 ``upSeq`` 同阶可比，§6.3 L404）。"""
        return self._prev_up_seq

    @property
    def closed(self) -> bool:
        return self._closed

    # ---- handler / 关联请求 ----
    def on(self, msg_type: str, handler: Handler) -> None:
        """注册某类下行消息的处理器（按 type 分派，同步回调）。"""
        self._handlers[msg_type].append(handler)

    def expect(self, key: tuple) -> asyncio.Future:
        """登记一个关联等待：``key`` 形如 ``("turn.decision", "reqId", req_id)``。

        收到匹配下行消息时以该消息置为结果；通道终结时置 :class:`ChannelClosed`。
        """
        fut: asyncio.Future = asyncio.get_running_loop().create_future()
        self._pending[key] = fut

        def forget(done: asyncio.Future) -> None:
            if self._pending.get(key) is done:
                del self._pending[key]

        fut.add_done_callback(forget)
        return fut

    def _resolve_pending(self, msg: Any) -> None:
        if msg.type == "turn.decision" and msg.decision == "holding":
            return  # 保留同一个等待，最终裁决可能与 holding 在同一批到达。
        for attr in ("reqId", "commandId", "callId", "responseId"):
            value = getattr(msg, attr, None)
            if value is None:
                continue
            fut = self._pending.pop((msg.type, attr, value), None)
            if fut is not None and not fut.done():
                fut.set_result(msg)

    def _fail_pending(self, exc: BaseException) -> None:
        for fut in self._pending.values():
            if not fut.done():
                fut.set_exception(exc)
        self._pending.clear()

    def abandon_function_calls(self) -> None:
        """人工接管时结束旧轮次的工具等待，``None`` 表示本次调用已撤销。"""
        for key, fut in tuple(self._pending.items()):
            if key[0] == "cmd.function_result" and not fut.done():
                fut.set_result(None)

    # ---- 发送 ----
    def _envelope(self, msg_type: str, **fields: Any) -> dict[str, Any]:
        self._up_seq += 1
        return {
            "protocolVersion": 1,
            "sessionId": self._session_id,
            "generation": self._hello_generation if msg_type == "session.prepared" else self._generation,
            "epoch": self._epoch,
            "seq": self._up_seq,
            "messageId": uuid.uuid4().hex,
            "type": msg_type,
            **fields,
        }

    def _enqueue(self, prio: int, kind: str, payload: Any) -> None:
        if self._closed:
            raise ChannelClosed("控制通道已关闭")
        try:
            self._q.put_nowait((prio, next(self._q_seq), kind, payload))
        except asyncio.QueueFull:
            # 完全拥塞：关闭连接进入恢复（§6.3 L405），不无限堆积
            logger.error("【控制】发送队列满（拥塞），关闭连接进入恢复")
            self._drop_transport()

    async def send(self, msg_type: str, **fields: Any) -> dict[str, Any]:
        """发一条上行控制消息（自动补齐信封公共字段），返回所发信封。"""
        env = self._envelope(msg_type, **fields)
        self._enqueue(_PRIO_CONTROL, "text", json.dumps(env, ensure_ascii=False))
        return env

    async def send_pcm(self, stream_id: int, chunk_seq: int, pcm: bytes) -> None:
        """发一个 PCM 二进制帧（媒体优先级，控制消息插队在前）。"""
        frame = encode_pcm_frame(stream_id, chunk_seq, pcm)
        self._enqueue(_PRIO_MEDIA, "binary", frame)

    async def flush(self, timeout: float = _FLUSH_TIMEOUT_S) -> bool:
        """排空栅栏：等此刻已入队的帧（含 PCM）全部写出后再返回，供段尾对账前调用。

        返回 ``False`` 表示超时／通道不可用——调用方仍应发 ``audio.end``，让 Java 按
        实收字节对账失败并如实标记缺口（§6.4 L414），**绝不伪造完整 PCM**。
        """
        if self._closed or self._transport is None:
            return False
        try:
            await asyncio.wait_for(self._q.join(), timeout)
            return True
        except asyncio.TimeoutError:
            logger.warning("【控制】发送队列排空超时（%.1fs），本段归档可能缺块", timeout)
            return False

    def _drop_transport(self) -> None:
        transport, self._transport = self._transport, None
        if transport is not None:
            # 对端关了 WebSocket 后仍须释放传输对象持有的 HTTP session。
            task = asyncio.create_task(self._close_transport(transport))
            self._transport_close_tasks.add(task)
            task.add_done_callback(self._transport_close_tasks.discard)

    async def _close_transport(self, transport: _WsTransport) -> None:
        try:
            await transport.close()
        except Exception as exc:  # noqa: BLE001 关闭失败不阻断重连或清理
            logger.warning("【控制】连接清理失败：%s", exc)

    # ---- 连接生命周期 ----
    async def connect(self) -> None:
        """启动后台收发／重连任务（非阻塞）；首次连上后 ``wait_connected`` 返回。"""
        if self._closed:
            raise ChannelClosed("控制通道已关闭")
        if self._run_task is None:
            self._run_task = asyncio.create_task(self._run(), name=f"java-channel-{self._session_id}")

    async def wait_connected(self, timeout: float = HANDSHAKE_TIMEOUT_S) -> None:
        await asyncio.wait_for(self._connected.wait(), timeout)

    async def _run(self) -> None:
        attempt = 0
        deadline = time.monotonic() + RECONNECT_WINDOW_S
        while not self._closed:
            try:
                await self._connect_once()
                self._connected.set()
                attempt, deadline = 0, time.monotonic() + RECONNECT_WINDOW_S
                await self._pump()
            except asyncio.CancelledError:
                raise
            except Exception as exc:  # noqa: BLE001 任何连接级异常都进入重连判定
                logger.warning("【控制】连接中断：%s", exc)
            finally:
                self._connected.clear()
                self._drop_transport()
            if self._closed:
                break
            if attempt >= MAX_RECONNECT_ATTEMPTS or time.monotonic() >= deadline:
                logger.error("【控制】重连耗尽（%d 次／%.0fs 窗口），终结通道",
                             attempt, RECONNECT_WINDOW_S)
                break
            attempt += 1
            await asyncio.sleep(min(1.0 * attempt, 3.0))  # 有界退避后回呈最新令牌重连
        self._closed = True
        self._fail_pending(ChannelClosed("控制通道已关闭"))
        if self._on_terminal is not None:
            await self._on_terminal()

    async def _connect_once(self) -> None:
        self._epoch += 1
        # 重置前留存上个 epoch 的上行水位：Java 的 resync.upSeq 是它在同一 epoch 消费到的最高序号，
        # 两者同阶可比，据此判定断连期间丢了多少上行帧（§6.3 L404「消息水位」）。
        self._prev_up_seq = self._up_seq
        self._up_seq = 0
        self._transport = await self._connect_fn(self._ws_url, self._reconnect_token)
        logger.info("【控制】已连接 owner（epoch=%d，回呈令牌）", self._epoch)

    async def _pump(self) -> None:
        reader = asyncio.create_task(self._reader(), name="jc-reader")
        writer = asyncio.create_task(self._writer(), name="jc-writer")
        try:
            done, _ = await asyncio.wait({reader, writer}, return_when=asyncio.FIRST_COMPLETED)
            for task in done:
                if task.exception() is not None:
                    raise task.exception()  # 触发上层重连
        finally:
            for task in (reader, writer):
                task.cancel()
            await asyncio.gather(reader, writer, return_exceptions=True)

    async def _writer(self) -> None:
        while not self._closed and self._transport is not None:
            prio, _, kind, payload = await self._q.get()
            try:
                transport = self._transport
                if transport is None:
                    break
                try:
                    if kind == "text":
                        await asyncio.wait_for(transport.send_str(payload), _WRITE_TIMEOUT_S)
                    else:
                        await asyncio.wait_for(transport.send_bytes(payload), _WRITE_TIMEOUT_S)
                except asyncio.TimeoutError as exc:
                    raise ControlChannelError("socket 写超时") from exc
            finally:
                # 无论写出、连接已断（break）还是抛错都要结账，否则 :meth:`flush` 的
                # join() 会因残留计数永久阻塞（超时只能兜住一次，之后每次排空都失效）。
                self._q.task_done()

    async def _reader(self) -> None:
        while not self._closed and self._transport is not None:
            msg = await self._transport.receive()
            if msg.kind == "close":
                if msg.data in _TERMINAL_CLOSE_REASONS:
                    logger.info("【控制】owner 关闭连接 reason=%s", msg.data)
                    self._closed = True
                return
            if msg.kind == "text":
                self._on_text(msg.data)

    def _on_text(self, raw: str) -> None:
        try:
            parsed = parse_control_message(raw)
        except ContractViolation as exc:
            logger.warning("【控制】非法下行消息已丢弃（fail-closed）：%s", exc)
            return
        self._down_seq = max(self._down_seq, parsed.seq)
        token = getattr(parsed, "reconnectToken", None)
        if token is not None:  # 只保存最新重连令牌，重连时回呈（不自签）
            self._reconnect_token = token.get_secret_value()
        if parsed.type == "session.hello":
            self._hello_generation = parsed.generation
        elif parsed.type == "cmd.resume":
            self._generation = parsed.nextGeneration  # 代次由 owner 的 resume 推进
        elif parsed.type == "session.resync":
            self._align_up_watermark(parsed)
        self._resolve_pending(parsed)
        for handler in self._handlers.get(parsed.type, ()):
            handler(parsed)

    def _align_up_watermark(self, resync: Any) -> None:
        """对齐上行消息水位（§6.3 L404）：Java 回告它在**刚结束的 epoch** 消费到的最高上行 seq。

        小于本地实发数即证明断连期间丢了上行帧。上行都是瞬时事件上报（``response.done``／
        ``playback.*``／``turn.user_final`` 等），无从重发也无重发价值——故如实记为运维事件，
        由 resync 回放的命令结果与播放状态（:meth:`_CallController._on_resync`）把两端状态拉齐，
        而不是假装没丢。
        """
        lost = self._prev_up_seq - resync.upSeq
        if lost > 0:
            logger.warning(
                "【控制】重连水位对账：上个 epoch 实发 %d、owner 实收 %d，丢失 %d 条上行帧",
                self._prev_up_seq, resync.upSeq, lost,
            )
        else:
            logger.info("【控制】重连水位对账一致（upSeq=%d）", resync.upSeq)

    # ---- 关闭 ----
    async def aclose(self) -> None:
        """幂等终结：停后台任务、关连接、挂起 Future 置异常。"""
        if self._closed and self._run_task is None and not self._transport_close_tasks:
            return
        self._closed = True
        self._drop_transport()
        if self._run_task is not None:
            self._run_task.cancel()
            await asyncio.gather(self._run_task, return_exceptions=True)
            self._run_task = None
        self._fail_pending(ChannelClosed("控制通道已关闭"))
        await asyncio.gather(*self._transport_close_tasks)
