"""Starlette 应用装配：WebSocket 端点、健康检查、并发闸门与进程级共享资源。

对外表现为一个**阿里云百炼 Omni Realtime 语音识别兼容端点**，因此 smart-aster 的
``DashScopeQwenAsrClient`` 只需把 ``ivr.dashscope.websocket-url`` 指向本服务即可零改动接入：

* 握手：``ws://<host>:<port>/api-ws/v1/realtime?model=<model>``（定位可信内网、免鉴权；
  ``Authorization`` 头若携带一律忽略）；
* 上行音频字段兼容 SDK 的 ``audio`` 与 OpenAI Realtime 风格的 ``delta``（Base64 PCM）；
* 下行为 ``conversation.item.input_audio_transcription.*`` 系列事件，字段与 Java 侧
  ``OmniRealtimeCallback.onEvent`` 逐一对齐。
"""

from __future__ import annotations

import contextlib
import json
import logging
import os
import time
from concurrent.futures import ThreadPoolExecutor
from typing import Any, Dict, Optional

from starlette.applications import Starlette
from starlette.responses import JSONResponse
from starlette.routing import Route, WebSocketRoute
from starlette.websockets import WebSocket, WebSocketDisconnect, WebSocketState

from . import __version__
from . import audio as audio_util
from .backend import AsrBackend, create_backend
from .config import AdapterConfig, load_config, to_dict
from .session import AsrSession, SessionState

log = logging.getLogger("asr.server")

CLOSE_NORMAL = 1000
CLOSE_POLICY_VIOLATION = 1008
CLOSE_TRY_AGAIN_LATER = 1013


def setup_logging(level: str = "INFO") -> None:
    """统一日志格式；已被宿主进程配置过 handler 时只调整级别，不重复挂载"""
    numeric = getattr(logging, str(level or "INFO").upper(), logging.INFO)
    root = logging.getLogger()
    if not root.handlers:
        handler = logging.StreamHandler()
        handler.setFormatter(
            logging.Formatter("%(asctime)s %(levelname)-5s [%(name)s] %(message)s", "%Y-%m-%d %H:%M:%S")
        )
        root.addHandler(handler)
    root.setLevel(numeric)
    for noisy in ("httpx", "httpcore", "uvicorn.access"):
        logging.getLogger(noisy).setLevel(max(numeric, logging.WARNING))


class SessionManager:
    """进程级共享资源与并发闸门

    转写后端（含 httpx 连接池）与 VAD 线程池是重资源，进程内单例复用；并发会话数集中管控，
    超限直接以 1013 拒绝握手，而不是让请求排队后集体超时。
    """

    def __init__(self, cfg: AdapterConfig) -> None:
        self._cfg = cfg
        self._backend: AsrBackend = create_backend(cfg)
        self._workers = self._worker_count(cfg)
        self._executor = ThreadPoolExecutor(max_workers=self._workers, thread_name_prefix="asr-vad")
        self._sessions: Dict[str, AsrSession] = {}
        self._total = 0
        self._rejected = 0
        self._started_at = time.time()
        log.info("[asr] 共享资源就绪: backend=%s, vad=%s, vadWorkers=%d, 并发上限=%d",
                 self._backend.name, cfg.vad.provider, self._workers, cfg.server.max_sessions)

    @staticmethod
    def _worker_count(cfg: AdapterConfig) -> int:
        cpu = os.cpu_count() or 2
        return max(2, min(8, cpu, cfg.server.max_sessions))

    @property
    def backend(self) -> AsrBackend:
        return self._backend

    @property
    def executor(self) -> ThreadPoolExecutor:
        return self._executor

    @property
    def config(self) -> AdapterConfig:
        return self._cfg

    def try_acquire(self) -> bool:
        if len(self._sessions) >= max(1, self._cfg.server.max_sessions):
            self._rejected += 1
            return False
        return True

    def register(self, session: AsrSession) -> None:
        self._sessions[session.session_id] = session
        self._total += 1
        log.info("[asr] 会话接入: id=%s, 当前并发=%d/%d, 累计=%d",
                 session.session_id, len(self._sessions), self._cfg.server.max_sessions, self._total)

    def unregister(self, session: AsrSession) -> None:
        self._sessions.pop(session.session_id, None)
        log.info("[asr] 会话释放: id=%s, 当前并发=%d/%d",
                 session.session_id, len(self._sessions), self._cfg.server.max_sessions)

    def stats(self) -> Dict[str, Any]:
        return {
            "active_sessions": len(self._sessions),
            "max_sessions": self._cfg.server.max_sessions,
            "total_sessions": self._total,
            "rejected_sessions": self._rejected,
            "uptime_s": int(time.time() - self._started_at),
            "backend": self._backend.name,
            "backend_base_url": self._cfg.backend.base_url,
            "vad": self._cfg.vad.provider,
            "model": self._cfg.model.default_model,
            "input_sample_rate": self._cfg.model.input_sample_rate,
            "transcribe_sample_rate": self._cfg.model.transcribe_sample_rate,
            "version": __version__,
        }

    async def shutdown(self) -> None:
        for session in list(self._sessions.values()):
            with contextlib.suppress(Exception):
                await session.close("服务停机")
        self._sessions.clear()
        self._executor.shutdown(wait=False)
        await self._backend.close()
        log.info("[asr] 共享资源已释放")


def create_app(cfg: AdapterConfig) -> Starlette:
    """构建 Starlette 应用（同时完成进程级共享资源的初始化）"""
    audio_util.configure_resample("auto")
    manager = SessionManager(cfg)

    @contextlib.asynccontextmanager
    async def lifespan(_app: Starlette):
        yield
        await manager.shutdown()

    async def healthz(_request) -> JSONResponse:  # noqa: ANN001
        payload = manager.stats()
        payload["backend_alive"] = await manager.backend.health()
        return JSONResponse(payload, status_code=200 if payload["backend_alive"] else 503)

    async def index(_request) -> JSONResponse:  # noqa: ANN001
        return JSONResponse({
            "service": "qwen3-asr-realtime-ws-adapter",
            "version": __version__,
            "protocol": "dashscope-omni-realtime-asr",
            "websocket_path": cfg.server.path,
            "usage": "ws://<host>:<port>%s?model=<model>" % cfg.server.path,
            "config": to_dict(cfg),
        })

    async def realtime(ws: WebSocket) -> None:
        await _handle_websocket(ws, cfg, manager)

    app = Starlette(
        debug=False,
        routes=[
            Route("/", index, methods=["GET"]),
            Route("/healthz", healthz, methods=["GET"]),
            WebSocketRoute(cfg.server.path, realtime),
        ],
        lifespan=lifespan,
    )
    if cfg.server.accept_any_path:
        # SDK 直接用 url 拼接 ?model=，运维侧可能经 Nginx 反代改写路径前缀，故挂通配路由兜底
        app.router.routes.append(WebSocketRoute("/{path:path}", realtime))
    app.state.manager = manager
    return app


async def _handle_websocket(ws: WebSocket, cfg: AdapterConfig, manager: SessionManager) -> None:
    """一条 WebSocket 连接的完整生命周期"""
    remote = _remote(ws)
    path = ws.scope.get("path", "")
    if not cfg.server.accept_any_path and path != cfg.server.path:
        log.warning("[asr] 拒绝非法路径握手: path=%s, remote=%s", path, remote)
        await _reject(ws, CLOSE_POLICY_VIOLATION, "unsupported path")
        return

    model = ws.query_params.get("model") or ""

    if not manager.try_acquire():
        log.error("[asr] 并发会话已达上限 %d, 拒绝新连接: remote=%s, model=%s",
                  cfg.server.max_sessions, remote, model or "-")
        await _reject(ws, CLOSE_TRY_AGAIN_LATER, "server busy: session limit reached")
        return

    # 不协商子协议：DashScope Java SDK 握手不携带 Sec-WebSocket-Protocol，服务端主动选定会导致握手失败
    await ws.accept()
    state = SessionState.create(model or None, cfg)

    async def send(event: Dict[str, Any]) -> None:
        await ws.send_text(json.dumps(event, ensure_ascii=False, separators=(",", ":")))

    session = AsrSession(
        cfg=cfg,
        backend=manager.backend,
        state=state,
        sender=send,
        remote=remote,
        executor=manager.executor,
    )
    manager.register(session)
    disconnect_code = CLOSE_NORMAL
    try:
        await session.start()
        disconnect_code = await _read_loop(ws, session, cfg)
    except WebSocketDisconnect as exc:
        disconnect_code = exc.code or CLOSE_NORMAL
        log.info("[asr] 客户端断开: id=%s, code=%s", session.session_id, disconnect_code)
    except Exception:  # noqa: BLE001 - 单连接异常不得影响进程
        log.exception("[asr] 连接处理异常: id=%s", session.session_id)
    finally:
        await session.close("disconnect:%s" % disconnect_code)
        manager.unregister(session)
        await _close_ws(ws, disconnect_code)


async def _read_loop(ws: WebSocket, session: AsrSession, cfg: AdapterConfig) -> int:
    """读循环：串行分发客户端事件，返回断开码"""
    limit = max(1024, cfg.server.max_message_bytes)
    while True:
        message = await ws.receive()
        message_type = message.get("type")
        if message_type == "websocket.disconnect":
            return int(message.get("code") or CLOSE_NORMAL)
        text = message.get("text")
        if text is None:
            raw = message.get("bytes")
            if not raw:
                continue
            text = raw.decode("utf-8", errors="replace")
        if not text:
            continue
        if len(text) > limit:
            log.error("[asr] 上行帧超出上限(%d>%d 字节), 已丢弃", len(text), limit)
            continue
        try:
            payload = json.loads(text)
        except json.JSONDecodeError as exc:
            log.warning("[asr] 非法 JSON 报文已忽略: %s, 前 120 字符=%s", exc, text[:120])
            continue
        if not isinstance(payload, dict):
            log.warning("[asr] 报文根节点不是对象, 已忽略")
            continue
        await session.handle_event(payload)
        if session.finish_requested:
            log.info("[asr] 客户端请求结束会话, 主动关闭连接: id=%s", session.session_id)
            return CLOSE_NORMAL


def _remote(ws: WebSocket) -> str:
    client = ws.scope.get("client")
    if not client:
        return "-"
    return f"{client[0]}:{client[1]}"


async def _reject(ws: WebSocket, code: int, reason: str) -> None:
    try:
        await ws.close(code=code, reason=reason)
    except Exception as exc:  # noqa: BLE001
        log.debug("[asr] 握手拒绝时 close 异常(可忽略): %s", exc)


async def _close_ws(ws: WebSocket, code: int) -> None:
    if ws.client_state == WebSocketState.DISCONNECTED or ws.application_state == WebSocketState.DISCONNECTED:
        return
    try:
        await ws.close(code=code)
    except Exception as exc:  # noqa: BLE001
        log.debug("[asr] 关闭连接异常(可忽略): %s", exc)


def build_app(config_path: Optional[str] = None) -> Starlette:
    """应用工厂：供 ``uvicorn app.server:build_app --factory`` 与本包 ``__main__`` 共用"""
    cfg = load_config(config_path)
    setup_logging(cfg.server.log_level)
    log.info("[asr] Qwen3-ASR WebSocket 适配层 v%s 启动中, 监听 %s:%d%s",
             __version__, cfg.server.host, cfg.server.port, cfg.server.path)
    return create_app(cfg)
