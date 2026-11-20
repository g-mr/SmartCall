"""应用节点侧推测读取预算；不代替 SDK 调度和 Java 响应／播放授权。

只约束本包装器交给 SDK 的增量。厂商客户端及 SDK 内部缓冲另行验证；
单个上游增量超过剩余额度时直接作废，不将其交给 SDK 或扩大候选缓存。
"""

import asyncio
from collections.abc import AsyncGenerator, Callable
from dataclasses import dataclass
from typing import TypeVar

T = TypeVar("T")
MAX_CANDIDATE_BYTES = 64 * 1024


@dataclass(frozen=True)
class CandidateScope:
    session_id: str
    generation: int
    snapshot_id: str
    utterance_id: str
    input_revision: int
    context_version: int
    attempt_id: str


class CandidateInvalidated(asyncio.CancelledError):
    """候选已失效，调用方不得把它解释为普通生成失败后自动重试。"""


class CandidateGate:
    def __init__(self, scope: CandidateScope, *, ttl_ms: int, max_bytes: int):
        if (type(ttl_ms) is not int or not 0 < ttl_ms <= 10000
                or type(max_bytes) is not int or not 0 < max_bytes <= MAX_CANDIDATE_BYTES):
            raise ValueError("invalid_candidate_budget")
        self.scope = scope
        self.max_bytes = max_bytes
        self.read_bytes = 0
        self.response_id: str | None = None
        self.reason: str | None = None
        self._deadline = asyncio.get_running_loop().time() + ttl_ms / 1000
        self._accepted = asyncio.Event()
        self._task: asyncio.Task | None = None
        self._timeout: asyncio.Timeout | None = None

    def _valid(self) -> bool:
        if self.reason is not None:
            return False
        if self.response_id is None and asyncio.get_running_loop().time() >= self._deadline:
            self.cancel("candidate_expired")
            return False
        return True

    def accept(self, scope: CandidateScope, response_id: str) -> bool:
        """仅由验证过 response.accepted 的控制入口调用；重复相同确认幂等。"""
        if (scope != self.scope or not response_id or not self._valid()
                or self.response_id not in (None, response_id)):
            return False
        self.response_id = response_id
        if self._timeout is not None:
            self._timeout.reschedule(None)
        self._accepted.set()
        return True

    def cancel(self, reason: str) -> None:
        """接管、续说、代次改变或控制失联立即撤销，不等待读满缓冲。"""
        if self.reason is not None:
            return
        self.reason = reason
        self._accepted.set()
        if self._task is not None and self._task is not asyncio.current_task():
            self._task.cancel()

    async def stream(self, source: AsyncGenerator[T, None], size_of: Callable[[T], int]) -> AsyncGenerator[T, None]:
        # A semantic retry may read a new stream, with the same deadline and budget.
        if self._task is not None:
            raise RuntimeError("candidate_stream_already_active")
        self._task = asyncio.current_task()
        try:
            async with asyncio.timeout_at(None if self.response_id else self._deadline) as timer:
                self._timeout = timer
                while True:
                    if not self._valid():
                        raise CandidateInvalidated(self.reason)
                    if self.response_id is None and self.read_bytes >= self.max_bytes:
                        await self._accepted.wait()
                        if not self._valid():
                            raise CandidateInvalidated(self.reason)
                    try:
                        item = await anext(source)
                    except StopAsyncIteration:
                        return
                    if not self._valid():
                        raise CandidateInvalidated(self.reason)
                    size = size_of(item)
                    if type(size) is not int or size < 0:
                        self.cancel("invalid_chunk_size")
                        raise CandidateInvalidated(self.reason)
                    if self.response_id is None:
                        if self.read_bytes + size > self.max_bytes:
                            self.cancel("candidate_capacity_exceeded")
                            raise CandidateInvalidated(self.reason)
                        self.read_bytes += size
                    yield item
        except TimeoutError:
            if self._timeout is None or not self._timeout.expired():
                self.cancel("upstream_failed")
                raise
            self.cancel("candidate_expired")
            raise CandidateInvalidated(self.reason) from None
        except asyncio.CancelledError:
            self.cancel("candidate_cancelled")
            raise
        except Exception:
            self.cancel("upstream_failed")
            raise
        finally:
            self._task = None
            self._timeout = None
            # 上游归本节点所有，取消在途读取后才能关闭异步生成器。
            async with asyncio.timeout(1):
                await source.aclose()
