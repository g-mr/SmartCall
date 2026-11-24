"""每通电话的资源栈：``AsyncExitStack`` 持有 SDK 对象、Token 管理器、连接池与后台任务。

契约（§6.5 L431-432）：
  * 初始化一项成功即登记清理，后续任一项失败都**逆序释放**已登记项，保证
    "全部初始化失败路径无泄漏"；
  * 单项释放失败只记录、不阻断其余释放（清理必须尽力而为）；
  * NLS Token 管理器按凭证在本通内去重：ASR 与阿里云 TTS 共用一个，
    **非 NLS 组合不创建也不预取 NLS Token**；
  * 池内／借出连接及补池／关闭任务都纳入本栈；后台 ``start`` 返回不等于 prepared。

本模块不读 env、不含业务分支；凭证一律来自 Java 会话快照（``session_contract``）。
"""

from __future__ import annotations

import asyncio
import contextlib
from typing import Any, Awaitable, Callable, Protocol

from .common.aliyun_token import AliyunTokenManager, StaticTokenManager
from .logging_utils import logger
from .session_contract import AliyunAkAuth, AliyunTokenAuth


class _AsyncCloseable(Protocol):
    async def aclose(self) -> None: ...


async def _close_quietly(label: str, obj: Any) -> None:
    """释放单个资源：无 ``aclose`` 跳过，失败只记录不抛（不阻断逆序释放）。"""
    aclose = getattr(obj, "aclose", None)
    if aclose is None:
        return
    try:
        await aclose()
    except Exception as exc:  # noqa: BLE001 清理尽力而为
        logger.warning("【资源释放】%s 失败（忽略，继续逆序释放）：%s", label, exc)


async def _cancel_task(task: asyncio.Task) -> None:
    """取消并回收后台任务；吞掉 CancelledError 与收尾异常。"""
    if task.done():
        return
    task.cancel()
    with contextlib.suppress(asyncio.CancelledError, Exception):
        await task


class PipelineResources:
    """一通电话的资源登记与逆序释放。工厂 ``create()`` 把资源登记进来。"""

    def __init__(self) -> None:
        self._stack = contextlib.AsyncExitStack()
        # 按凭证去重的 NLS Token 管理器：ASR 与阿里云 TTS 同一通共用一个实例
        self._token_managers: dict[tuple[str, ...], Any] = {}
        self._closed = False

    # ------------------------------------------------------------ 登记清理
    def push_closeable(self, obj: Any, *, label: str | None = None) -> Any:
        """登记一个带 ``aclose()`` 的资源（SDK 组件／连接池）；返回原对象便于链式。"""
        self._stack.push_async_callback(_close_quietly, label or type(obj).__name__, obj)
        return obj

    def push_task(self, task: asyncio.Task, *, label: str = "task") -> asyncio.Task:
        """登记后台任务：释放时取消并等待回收。"""
        self._stack.push_async_callback(_cancel_task, task)
        return task

    def push_callback(self, cb: Callable[[], Awaitable[None]], *, label: str = "callback") -> None:
        """登记自定义异步清理回调（失败只记录）。"""

        async def _run() -> None:
            try:
                await cb()
            except Exception as exc:  # noqa: BLE001
                logger.warning("【资源释放】%s 回调失败（忽略）：%s", label, exc)

        self._stack.push_async_callback(lambda: _run())

    # ------------------------------------------------- NLS Token 管理器（按通去重）
    def aliyun_token_manager(self, auth: AliyunAkAuth | AliyunTokenAuth) -> Any:
        """返回本通内按凭证去重的 NLS Token 管理器；首次创建即登记清理。

        ``AliyunAkAuth`` → 走 CreateToken 自刷新的 :class:`AliyunTokenManager`；
        ``AliyunTokenAuth`` → Java 预取 token 的只读 :class:`StaticTokenManager`
        （Python 只回呈不自签）。非 NLS 组合不会调用本方法，故不会创建 Token。
        """
        if isinstance(auth, AliyunAkAuth):
            key = (
                "ak",
                auth.ak_id.get_secret_value(),
                auth.token_endpoint,
                auth.region,
            )
        elif isinstance(auth, AliyunTokenAuth):
            key = ("token", auth.token.get_secret_value(), str(auth.expires_at))
        else:  # 非 NLS 认证误入：明确失败，不回退共享单例
            raise TypeError(f"NLS Token 管理器不支持的认证类型：{type(auth).__name__}")

        cached = self._token_managers.get(key)
        if cached is not None:
            return cached

        if key[0] == "ak":
            manager: Any = AliyunTokenManager(
                ak_id=auth.ak_id.get_secret_value(),
                ak_secret=auth.ak_secret.get_secret_value(),
                endpoint=auth.token_endpoint,
                region=auth.region,
            )
        else:
            manager = StaticTokenManager(
                token=auth.token.get_secret_value(),
                expires_at=auth.expires_at,
            )
        self._token_managers[key] = manager
        # 登记清理（AliyunTokenManager 持有 aiohttp session；Static 无 aclose 会跳过）
        self.push_closeable(manager, label="NLS TokenManager")
        return manager

    # ------------------------------------------------------------ 生命周期
    async def aclose(self) -> None:
        """逆序释放全部已登记资源；幂等（重复调用只释放一次）。"""
        if self._closed:
            return
        self._closed = True
        self._token_managers.clear()
        # AsyncExitStack 以 LIFO（登记逆序）执行回调；_close_quietly 已吞异常
        await self._stack.aclose()
