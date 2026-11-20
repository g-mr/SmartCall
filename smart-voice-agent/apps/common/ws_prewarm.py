"""WebSocket 预热连接池：电话接通时 ASR/TTS 立刻有热连接可用。

各家语音网关都有"空闲即断"的约束（阿里 NLS 连接建立后 10 秒内不发指令
就作废；豆包 TTS 长时间不发数据会触发空闲超时断开）。因此不能简单地
"提前连好放着"，本池的做法是：

  * 后台守护任务始终保持 N 条"新鲜"连接（默认 1 条）；
  * 连接寿命超过 max_age 即视为可能已坏，主动关闭并立刻补一条新的
    —— 保证池里的连接永远距离服务端空闲红线很远；
  * 可选 warmup 回调在建连后立即执行协议级握手（如豆包 StartConnection），
    握手失败的连接直接丢弃，进一步保证池里都是验证过的可用连接；
  * acquire() 取连接时二次校验寿命与存活状态，坏的直接丢弃换新连接，
    确保业务侧永远拿不到坏连接；
  * 连接取走后即归业务方所有（发指令后寿命约束解除），用完由业务方关闭，
    池子会自动补充新连接。

**就绪语义（§6.5 L432）**：``start()`` 只是把守护任务丢到后台，返回**不等于就绪**。
首次填充是有界的——连续失败达到上限即落定失败并停止重试，调用方必须
``await wait_ready()`` 拿到可验证结果后才能对外宣称 prepared；预热或鉴权失败
一律抛出，不得假报就绪。已就绪之后的补池失败只降频重试（``acquire()`` 会现场
拨号，不影响业务）。
"""

from __future__ import annotations

import asyncio
import ssl
import time
from collections.abc import Awaitable, Callable

import certifi
from websockets.asyncio.client import ClientConnection, connect
from websockets.protocol import State

from ..logging_utils import logger, redact_secrets

# TLS 上下文全局复用（certifi CA，避免容器内系统证书缺失）
_ssl_ctx = ssl.create_default_context(cafile=certifi.where())

# ponytail: 有界失败的两个默认值留在池内而非 config.py——它们不是网关特性而是
# "多久判定预热不可用"的协议节奏，且必须小于 Java 侧 30s 的 prepared 等待上限。
# 升级触发条件：出现需要按部署环境分别调这两值的网关时，再提到 config.py 显式注入。
DEFAULT_MAX_INIT_FAILURES = 2
DEFAULT_READY_TIMEOUT = 12.0


class PrewarmError(RuntimeError):
    """预热未能在有界尝试内就绪（建连／握手／鉴权失败或超时）。

    消息只带池名、尝试次数与底层异常类型＋**脱敏后**文本（约束见
    :meth:`PrewarmWsPool._fail_init`），调用方据此在 ``session.prepared``
    之前失败，触发资源逆序清理、不拨 SIP 腿（§3.1 L127）。
    """


class PrewarmWsPool:
    """保持若干条新鲜 NLS WebSocket 连接的预热池。"""

    def __init__(
        self,
        *,
        name: str,
        url_provider: Callable[[], Awaitable[str]],
        size: int = 1,
        max_age: float = 8.0,
        connect_timeout: float = 5.0,
        headers_provider: Callable[[], Awaitable[dict[str, str]]] | None = None,
        warmup: Callable[[ClientConnection], Awaitable[None]] | None = None,
        max_init_failures: int = DEFAULT_MAX_INIT_FAILURES,
        ready_timeout: float = DEFAULT_READY_TIMEOUT,
    ) -> None:
        """
        Args:
            name: 池名（日志用，如 "ASR" / "TTS"）
            url_provider: 异步返回带 token 的完整 wss 地址（token 可能会刷新，
                每次拨号都重新取）
            size: 保持的预热连接数
            max_age: 连接最大寿命（秒），超过即轮换
            connect_timeout: 单次拨号超时（秒）
            headers_provider: 异步返回握手 HTTP header（豆包等走 header 鉴权的网关）
            warmup: 建连后立即执行的协议级握手校验（抛异常＝连接不可用，丢弃）
            max_init_failures: 首次填充允许的连续失败次数，达到即落定失败并停止重试
            ready_timeout: :meth:`wait_ready` 的默认等待上限（秒）
        """
        self._name = name
        self._url_provider = url_provider
        self._size = max(1, size)
        self._max_age = max_age
        self._connect_timeout = connect_timeout
        self._headers_provider = headers_provider
        self._warmup = warmup
        self._max_init_failures = max(1, max_init_failures)
        self._ready_timeout = ready_timeout
        # (连接, 建立时刻) 列表；坏/过期连接由守护任务清理
        self._ready: list[tuple[ClientConnection, float]] = []
        self._refresher: asyncio.Task[None] | None = None
        self._closed = False
        self._lock = asyncio.Lock()
        self._refill_needed = asyncio.Event()
        # 首次填充的结果：Event 落定即代表"已知"，_init_error 区分就绪／失败
        self._init_done = asyncio.Event()
        self._init_error: PrewarmError | None = None
        self._ready_once = False
        # 后台关闭任务（轮换丢弃／acquire 丢弃的脏连接）：登记后由 aclose 回收，
        # 避免会话结束时留下孤儿任务与未关 socket（§6.5 L432：关闭任务纳入资源管理）
        self._closing: set[asyncio.Task[None]] = set()

    # ---------------------------------------------------------------- 生命周期
    def start(self) -> None:
        """启动预热守护任务（幂等）。**返回不等于就绪**，须再 await :meth:`wait_ready`。"""
        if self._refresher is None or self._refresher.done():
            self._closed = False
            # 重新起跑（首次启动或上一轮已有界失败）：清掉旧结果，重走一次有界尝试
            self._init_done.clear()
            self._init_error = None
            self._ready_once = False
            self._refresher = asyncio.create_task(
                self._refresh_loop(), name=f"PrewarmWsPool[{self._name}]"
            )

    async def wait_ready(self, timeout: float | None = None) -> None:
        """等首次预热落定；失败或超时抛 :class:`PrewarmError`（绝不假报就绪）。

        正常返回则保证池内已有 ``size`` 条经握手校验的新鲜连接，调用方才可对外
        宣称就绪（§6.5 L432：后台 ``start`` 返回不等于 prepared）。
        """
        if self._refresher is None:
            raise PrewarmError(f"{self._name}连接池预热未启动，无法确认就绪")
        limit = self._ready_timeout if timeout is None else timeout
        try:
            await asyncio.wait_for(self._init_done.wait(), timeout=limit)
        except asyncio.TimeoutError:
            # 未知结果不得报作成功：超时就如实报超时，由调用方在 prepared 前失败
            raise PrewarmError(f"{self._name}连接池预热在 {limit:.1f}s 内未就绪") from None
        if self._init_error is not None:
            raise self._init_error

    def _mark_ready(self, elapsed_ms: float) -> None:
        """首次填满即落定就绪（幂等）；已落定失败时不覆盖失败结果。"""
        if self._ready_once or self._init_error is not None:
            return
        self._ready_once = True
        logger.info("【%s连接池】预热完成，建连耗时 %.0fms", self._name, elapsed_ms)
        self._init_done.set()

    def _fail_init(self, reason: str) -> None:
        """落定预热失败（幂等，已就绪则忽略）。

        ``reason`` 必须是**已脱敏**文本：NLS 的 wss 地址把 token 放在 query 上，而原始异常文本
        （如 ``InvalidURI.__str__`` 的 ``f"{uri} isn't a valid URI: {msg}"``）会回显整个 URL，
        故调用方一律先过 :func:`~apps.logging_utils.redact_secrets` 再拼进来（§3.4 L119：凭证
        禁止进入日志／trace／repr／异常原文，失败日志同样不得输出完整 URL 与 headers）。
        脱敏后仍保留类型名与主机／路径，运维据此即可分辨是 endpoint 配错还是鉴权被拒。
        """
        if self._init_done.is_set():
            return
        self._init_error = PrewarmError(reason)
        self._init_done.set()

    async def aclose(self) -> None:
        """停止守护并关闭池内所有连接。"""
        self._closed = True
        if self._refresher is not None:
            self._refresher.cancel()
            try:
                await self._refresher
            except (asyncio.CancelledError, Exception):
                pass
            self._refresher = None
        async with self._lock:
            ready, self._ready = self._ready, []
        for ws, _ in ready:
            await self._safe_close(ws)
        if self._closing:
            # 等已登记的后台关闭任务收尾，不把未完成的关闭丢给事件循环
            await asyncio.gather(*list(self._closing), return_exceptions=True)

    # ---------------------------------------------------------------- 取连接
    async def acquire(self) -> tuple[ClientConnection, bool]:
        """取一条可用连接。

        Returns:
            (连接, 是否命中预热)。命中预热时基本是 0 耗时；未命中则现场拨号。
        """
        async with self._lock:
            # 借走连接就立即唤醒补池。预生成被新输入替代时，下一次 TTS 往往
            # 不到 500ms 就到；只靠一秒轮询会让它额外支付现场建连耗时。
            self._refill_needed.set()
            while self._ready:
                ws, born = self._ready.pop()
                if self._is_fresh(ws, born):
                    return ws, True
                # 过期/已断开的连接直接丢弃
                self._close_in_background(ws)
        # 池空或全部过期：现场拨号（守护任务随后会自动补充）
        t0 = time.perf_counter()
        ws = await self._dial()
        logger.info(
            "【%s连接池】预热未命中，现场建连耗时 %.0fms",
            self._name,
            (time.perf_counter() - t0) * 1000,
        )
        return ws, False

    # ---------------------------------------------------------------- 内部
    def _is_fresh(self, ws: ClientConnection, born: float) -> bool:
        return ws.state is State.OPEN and (time.time() - born) <= self._max_age

    def _close_in_background(self, ws: ClientConnection) -> None:
        """后台关闭一条被丢弃的连接，并登记任务以便 :meth:`aclose` 回收。"""
        task = asyncio.create_task(self._safe_close(ws))
        self._closing.add(task)
        task.add_done_callback(self._closing.discard)

    async def _dial(self) -> ClientConnection:
        url = await self._url_provider()
        headers = await self._headers_provider() if self._headers_provider else None
        ws = await asyncio.wait_for(
            connect(
                url,
                additional_headers=headers,
                ssl=_ssl_ctx if url.startswith("wss://") else None,
                max_size=None,  # 不限制单帧大小（TTS 音频帧可能较大）
                open_timeout=self._connect_timeout,
                close_timeout=2.0,
                # 空闲连接由本池主动轮换，无需协议层 ping
                ping_interval=None,
            ),
            timeout=self._connect_timeout + 1.0,
        )
        if self._warmup is not None:
            try:
                # 协议级握手校验：失败的连接不能进池，立刻关闭
                await asyncio.wait_for(self._warmup(ws), timeout=self._connect_timeout)
            except BaseException:
                await self._safe_close(ws)
                raise
        return ws

    async def _refresh_loop(self) -> None:
        """守护循环：清理过期连接、补足预热数量。首次填充有界（见 :meth:`wait_ready`）。"""
        init_failures = 0
        try:
            while not self._closed:
                self._refill_needed.clear()
                try:
                    async with self._lock:
                        keep: list[tuple[ClientConnection, float]] = []
                        for ws, born in self._ready:
                            # 留 1.5 秒提前量轮换，保证 acquire 拿到时仍然新鲜
                            if ws.state is State.OPEN and (time.time() - born) < self._max_age - 1.5:
                                keep.append((ws, born))
                            else:
                                self._close_in_background(ws)
                        self._ready = keep
                        missing = self._size - len(self._ready)

                    for _ in range(missing):
                        t0 = time.perf_counter()
                        ws = await self._dial()
                        async with self._lock:
                            if self._closed:
                                await self._safe_close(ws)
                                return
                            self._ready.append((ws, time.time()))
                            full = len(self._ready) >= self._size
                        if full:
                            self._mark_ready((time.perf_counter() - t0) * 1000)
                except asyncio.CancelledError:
                    raise
                except Exception as e:
                    # 异常文本一律先脱敏再落任何出口（§3.4 L119）：NLS 把 token 挂在 wss 地址的
                    # query 上，而 websockets 的 InvalidURI.__str__ 会把整个 URI 原样回显。日志会被
                    # filebeat 采进 ELK，暴露面比上抛消息更大，故不存在"只落本地日志就安全"的例外。
                    detail = redact_secrets(e)
                    if self._ready_once:
                        # 已就绪过：补池失败不影响业务（acquire 会现场拨号），降频重试
                        logger.warning("【%s连接池】补池建连失败：%s，2 秒后重试", self._name, detail)
                        await asyncio.sleep(2.0)
                        continue
                    init_failures += 1
                    if init_failures >= self._max_init_failures:
                        # 有界失败：不再无限重试，将失败如实交给 wait_ready 的调用方
                        logger.error(
                            "【%s连接池】预热连续失败 %d 次，判定不可就绪：%s",
                            self._name, init_failures, detail,
                        )
                        self._fail_init(
                            f"{self._name}连接池预热连续失败 {init_failures} 次："
                            f"{type(e).__name__}: {detail}"
                        )
                        return
                    logger.warning(
                        "【%s连接池】预热建连失败（%d/%d）：%s，2 秒后重试",
                        self._name, init_failures, self._max_init_failures, detail,
                    )
                    await asyncio.sleep(2.0)
                    continue

                try:
                    await asyncio.wait_for(self._refill_needed.wait(), timeout=1.0)
                except asyncio.TimeoutError:
                    pass  # 保留定期巡检，轮换过期/被服务端关闭的空闲连接。
        finally:
            # 任务无论因何退出（关闭／取消／有界失败），都不得让 wait_ready 永远挂着
            if not self._init_done.is_set():
                self._fail_init(f"{self._name}连接池预热守护任务已结束但从未就绪")

    @staticmethod
    async def _safe_close(ws: ClientConnection) -> None:
        try:
            await ws.close()
        except Exception:
            pass
