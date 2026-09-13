"""Starlette 应用装配：WebSocket 端点、健康检查、并发闸门与进程级共享资源。

对外表现为一个**阿里云百炼 Omni Realtime V3 兼容端点**，因此 smart-aster 的
``BailianRealtimeOmniV3Session`` 只需把 ``url`` 指向本服务即可零改动接入：

* 握手：``ws://<host>:<port>/api-ws/v1/realtime?model=<model>``，头部 ``Authorization: Bearer <key>``；
* 上行音频字段名兼容 SDK 的 ``audio`` 与 OpenAI Realtime 风格的 ``delta``；
* 下行音频为 24kHz / 16bit / 单声道 PCM 的 Base64，事件字段与 Java 侧 ``dispatch()`` 逐一对齐。
"""

from __future__ import annotations

import contextlib
import json
import logging
import os
import time
from concurrent.futures import ThreadPoolExecutor
from typing import Any, Dict, Optional, Tuple

from starlette.applications import Starlette
from starlette.responses import JSONResponse
from starlette.routing import Route, WebSocketRoute
from starlette.websockets import WebSocket, WebSocketDisconnect, WebSocketState

from . import __version__
from . import audio as audio_util
from .asr.transcriber import Transcriber, create_transcriber
from .backend.base import OmniBackend, create_backend
from .config import AdapterConfig, load_config, to_dict
from .protocol import events
from .protocol.session_model import SessionState
from .session.omni_session import OmniSession

log = logging.getLogger("v3ws.server")

# WS 关闭码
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
    # 第三方库降噪：httpx 每请求一条 INFO，通话场景下会淹没关键日志
    for noisy in ("httpx", "httpcore", "uvicorn.access"):
        logging.getLogger(noisy).setLevel(max(numeric, logging.WARNING))


class SessionManager:
    """进程级共享资源与并发闸门

    推理后端（含 httpx 连接池）、ASR 模型与 VAD 线程池都是重资源，
    必须进程内单例复用；并发会话数在此集中管控，超限直接以 1013 拒绝握手，
    而不是让请求排队后集体超时——电话场景宁可快速失败让上游重试或转人工。
    """

    def __init__(self, cfg: AdapterConfig) -> None:
        self._cfg = cfg
        self._backend: OmniBackend = create_backend(cfg)
        self._transcriber: Transcriber = create_transcriber(cfg, self._backend)
        self._vad_workers = self._worker_count(cfg)
        self._executor = ThreadPoolExecutor(max_workers=self._vad_workers, thread_name_prefix="v3ws-vad")
        self._sessions: Dict[str, OmniSession] = {}
        self._total = 0
        self._rejected = 0
        self._started_at = time.time()
        log.info(
            "[v3ws] 共享资源就绪: backend=%s, asr=%s, vad=%s, vadWorkers=%d, 并发上限=%d",
            self._backend.name, self._transcriber.name, cfg.vad.provider,
            self._vad_workers, cfg.server.max_sessions,
        )

    @staticmethod
    def _worker_count(cfg: AdapterConfig) -> int:
        """VAD 线程数：帧推理约 0.3ms/32ms 帧，32 路并发也吃不满一个核，取小值即可"""
        cpu = os.cpu_count() or 2
        return max(2, min(8, cpu, cfg.server.max_sessions))

    @property
    def backend(self) -> OmniBackend:
        return self._backend

    @property
    def transcriber(self) -> Transcriber:
        return self._transcriber

    @property
    def executor(self) -> ThreadPoolExecutor:
        return self._executor

    @property
    def config(self) -> AdapterConfig:
        return self._cfg

    # ── 并发闸门 ──

    def try_acquire(self) -> bool:
        """占用一个会话名额；仅在事件循环内调用，无需加锁"""
        if len(self._sessions) >= max(1, self._cfg.server.max_sessions):
            self._rejected += 1
            return False
        return True

    def register(self, session: OmniSession) -> None:
        self._sessions[session.session_id] = session
        self._total += 1
        log.info("[v3ws] 会话接入: id=%s, 当前并发=%d/%d, 累计=%d",
                 session.session_id, len(self._sessions), self._cfg.server.max_sessions, self._total)

    def unregister(self, session: OmniSession) -> None:
        self._sessions.pop(session.session_id, None)
        log.info("[v3ws] 会话释放: id=%s, 当前并发=%d/%d",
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
            "asr": self._transcriber.name,
            "vad": self._cfg.vad.provider,
            "model": self._cfg.model.default_model,
            "input_sample_rate": self._cfg.model.input_sample_rate,
            "output_sample_rate": self._cfg.model.output_sample_rate,
            "version": __version__,
        }

    async def shutdown(self) -> None:
        for session in list(self._sessions.values()):
            with contextlib.suppress(Exception):
                await session.close("服务停机")
        self._sessions.clear()
        self._executor.shutdown(wait=False)
        await self._backend.close()
        await self._transcriber.close()
        log.info("[v3ws] 共享资源已释放")


def create_app(cfg: AdapterConfig) -> Starlette:
    """构建 Starlette 应用（同时完成进程级共享资源的初始化）"""
    audio_util.configure_resample(cfg.output.resample_provider)
    manager = SessionManager(cfg)

    async def healthz(_request) -> JSONResponse:  # noqa: ANN001 - Starlette Request
        payload = manager.stats()
        payload["backend_alive"] = await manager.backend.health()
        return JSONResponse(payload, status_code=200 if payload["backend_alive"] else 503)

    async def index(_request) -> JSONResponse:  # noqa: ANN001
        return JSONResponse({
            "service": "qwen3-omni-realtime-ws-adapter",
            "version": __version__,
            "protocol": "dashscope-omni-realtime-v3",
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
    )
    if cfg.server.accept_any_path:
        # SDK 直接用 param.url 拼接 ?model=，运维侧可能改写路径前缀（如经 Nginx 反代加前缀），
        # 故再挂一条通配 WS 路由兜底；精确路由优先匹配，语义不受影响
        app.router.routes.append(WebSocketRoute("/{path:path}", realtime))
    app.state.manager = manager
    app.add_event_handler("shutdown", manager.shutdown)
    return app


async def _handle_websocket(ws: WebSocket, cfg: AdapterConfig, manager: SessionManager) -> None:
    """一条 WebSocket 连接的完整生命周期"""
    remote = _remote(ws)
    path = ws.scope.get("path", "")
    if not cfg.server.accept_any_path and path != cfg.server.path:
        log.warning("[v3ws] 拒绝非法路径握手: path=%s, remote=%s", path, remote)
        await _reject(ws, CLOSE_POLICY_VIOLATION, "unsupported path")
        return

    model = ws.query_params.get("model") or ""
    if cfg.auth.require_model and not model:
        log.warning("[v3ws] 握手缺少 model 参数, 已拒绝: remote=%s", remote)
        await _reject(ws, CLOSE_POLICY_VIOLATION, "missing model query parameter")
        return

    ok, token = _authorized(cfg, ws.headers)
    if not ok:
        log.warning("[v3ws] 握手鉴权失败, 已拒绝: remote=%s, token=%s", remote, _mask(token))
        await _reject(ws, CLOSE_POLICY_VIOLATION, "invalid api key")
        return

    if not manager.try_acquire():
        log.error("[v3ws] 并发会话已达上限 %d, 拒绝新连接: remote=%s, model=%s",
                  cfg.server.max_sessions, remote, model or "-")
        await _reject(ws, CLOSE_TRY_AGAIN_LATER, "server busy: session limit reached")
        return

    # 不协商子协议：DashScope Java SDK 的握手请求不携带 Sec-WebSocket-Protocol，
    # 服务端若主动选定一个子协议，严格的客户端会因“未请求却返回”而判定握手失败
    await ws.accept()
    state = SessionState.create(model or None, cfg.model, cfg.vad)

    async def send(event: Dict[str, Any]) -> None:
        # ensure_ascii=False 让中文指令/转写以 UTF-8 原文传输，紧凑分隔符降低音频帧开销
        await ws.send_text(json.dumps(event, ensure_ascii=False, separators=(",", ":")))

    session = OmniSession(
        cfg=cfg,
        backend=manager.backend,
        transcriber=manager.transcriber,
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
        log.info("[v3ws] 客户端断开: id=%s, code=%s", session.session_id, disconnect_code)
    except Exception:  # noqa: BLE001 - 单连接异常不得影响进程
        log.exception("[v3ws] 连接处理异常: id=%s", session.session_id)
    finally:
        await session.close("disconnect:%s" % disconnect_code)
        manager.unregister(session)
        await _close_ws(ws, disconnect_code)


async def _read_loop(ws: WebSocket, session: OmniSession, cfg: AdapterConfig) -> int:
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
            # 单帧超限基本都是异常客户端；音频帧 100ms@16kHz Base64 后仅约 4.3KB，正常不会触达
            log.error("[v3ws] 上行帧超出上限(%d>%d 字节), 已丢弃", len(text), limit)
            continue
        try:
            payload = json.loads(text)
        except json.JSONDecodeError as exc:
            log.warning("[v3ws] 非法 JSON 报文已忽略: %s, 前 120 字符=%s", exc, text[:120])
            continue
        if not isinstance(payload, dict):
            log.warning("[v3ws] 报文根节点不是对象, 已忽略")
            continue
        await session.handle_event(payload)
        if session.finish_requested:
            log.info("[v3ws] 客户端请求结束会话, 主动关闭连接: id=%s", session.session_id)
            return CLOSE_NORMAL


def _authorized(cfg: AdapterConfig, headers) -> Tuple[bool, str]:  # noqa: ANN001 - Starlette Headers
    """校验 ``Authorization: Bearer <key>``；未配置 api_keys 时内网免鉴权"""
    raw = headers.get("authorization") or ""
    token = raw[7:].strip() if raw.lower().startswith("bearer ") else raw.strip()
    if not cfg.auth.api_keys:
        if token:
            log.debug("[v3ws] 未配置 auth.api_keys, 内网免鉴权放行(token 已忽略)")
        else:
            log.warning("[v3ws] 未配置 auth.api_keys 且客户端未携带凭证: 仅限可信内网使用")
        return True, token
    return (token in cfg.auth.api_keys), token


def _remote(ws: WebSocket) -> str:
    client = ws.scope.get("client")
    if not client:
        return "-"
    return f"{client[0]}:{client[1]}"


def _mask(token: str) -> str:
    if not token:
        return "<empty>"
    return f"***{token[-4:]}" if len(token) > 4 else "***"


async def _reject(ws: WebSocket, code: int, reason: str) -> None:
    """握手阶段拒绝：未 accept 时 close 会被 ASGI 服务器翻译为 HTTP 403"""
    try:
        await ws.close(code=code, reason=reason)
    except Exception as exc:  # noqa: BLE001 - 部分服务器不允许未 accept 即 close，忽略即可
        log.debug("[v3ws] 握手拒绝时 close 异常(可忽略): %s", exc)


async def _close_ws(ws: WebSocket, code: int) -> None:
    if ws.client_state == WebSocketState.DISCONNECTED or ws.application_state == WebSocketState.DISCONNECTED:
        return
    try:
        await ws.close(code=code)
    except Exception as exc:  # noqa: BLE001
        log.debug("[v3ws] 关闭连接异常(可忽略): %s", exc)


def build_app(config_path: Optional[str] = None) -> Starlette:
    """应用工厂：供 ``uvicorn app.server:build_app --factory`` 与本包 ``__main__`` 共用"""
    cfg = load_config(config_path)
    setup_logging(cfg.server.log_level)
    log.info("[v3ws] Qwen3-Omni WebSocket 适配层 v%s 启动中, 监听 %s:%d%s",
             __version__, cfg.server.host, cfg.server.port, cfg.server.path)
    return create_app(cfg)
