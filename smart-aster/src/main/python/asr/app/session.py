"""会话编排：一条 WebSocket 连接的完整识别生命周期。

职责：
    * 缓冲 Java 侧上行的 PCM 音频（``input_audio_buffer.append``）；
    * 用服务端 VAD 断句（Java 以 ``enableTurnDetection=true`` 连接，不主动 commit）；
    * 一句话结束后调用 Qwen3-ASR HTTP SSE 后端转写，产出
      ``conversation.item.input_audio_transcription.completed``；
    * 说话过程中周期性下发中间预览（``.text`` 事件的 ``stash``），供 Java 侧打断/关键字检测。

线程模型：读循环串行分发事件；VAD 帧推理放到线程池执行（避免阻塞事件循环）；转写为异步 HTTP，
每句一个后台任务并用锁串行化，断连时统一取消。
"""

from __future__ import annotations

import asyncio
import contextlib
import logging
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from typing import Any, Awaitable, Callable, Dict, List, Optional

from . import audio as audio_util
from . import protocol as ev
from .backend import AsrBackend, BackendError, clean_transcript, strip_rich_tokens
from .config import AdapterConfig
from .vad import TurnDetection, TurnDetector, create_shared_detector

log = logging.getLogger("asr.session")

Sender = Callable[[Dict[str, Any]], Awaitable[None]]


@dataclass
class SessionState:
    """单连接会话状态（协议视角）"""

    id: str
    model: str
    input_sample_rate: int
    transcribe_sample_rate: int
    language: str = "zh"
    corpus_text: str = ""
    turn_detection: TurnDetection = field(default_factory=TurnDetection)
    created_at: int = field(default_factory=ev.now_ms)

    @classmethod
    def create(cls, model: Optional[str], cfg: AdapterConfig) -> "SessionState":
        return cls(
            id=ev.new_session_id(),
            model=model or cfg.model.default_model,
            input_sample_rate=cfg.model.input_sample_rate,
            transcribe_sample_rate=cfg.model.transcribe_sample_rate or cfg.model.input_sample_rate,
            language=cfg.model.language,
            corpus_text=cfg.model.corpus_text,
            turn_detection=TurnDetection(
                threshold=cfg.vad.threshold,
                silence_duration_ms=cfg.vad.silence_duration_ms,
                prefix_padding_ms=cfg.vad.prefix_padding_ms,
            ),
        )

    def to_dict(self) -> Dict[str, Any]:
        """渲染协议会话对象（session.created / session.updated 复用）"""
        return {
            "id": self.id,
            "object": "realtime.session",
            "created_at": self.created_at // 1000,
            "model": self.model,
            "modalities": ["text"],
            "input_audio_format": "pcm",
            "input_sample_rate": self.input_sample_rate,
            "turn_detection": self.turn_detection.to_dict(),
            "input_audio_transcription": {
                "model": self.model,
                "language": self.language,
            },
        }


class AsrSession:
    """一条连接的识别会话"""

    def __init__(self, cfg: AdapterConfig, backend: AsrBackend, state: SessionState,
                 sender: Sender, remote: str, executor: ThreadPoolExecutor) -> None:
        self._cfg = cfg
        self._backend = backend
        self._state = state
        self._send = sender
        self._remote = remote
        self._executor = executor
        self._loop = asyncio.get_event_loop()

        detector = create_shared_detector(
            sample_rate=state.input_sample_rate,
            provider=cfg.vad.provider,
            threshold=state.turn_detection.threshold,
            device=cfg.vad.device,
            energy_threshold=cfg.vad.energy_threshold,
        )
        self._vad = TurnDetector(
            detector=detector,
            sample_rate=state.input_sample_rate,
            params=state.turn_detection,
            min_speech_ms=cfg.vad.min_speech_ms,
            max_utterance_ms=cfg.vad.max_utterance_ms,
        )

        self._item_id = ev.new_item_id()
        self._finished = False
        self.finish_requested = False
        # 串行化转写：中间预览与整句转写共用一把锁，避免相互重叠打爆 GPU
        self._transcribe_lock = asyncio.Lock()
        self._final_inflight = False
        self._tasks: List[asyncio.Task] = []
        self._partial_task: Optional[asyncio.Task] = None
        self._last_partial_len = 0

    @property
    def session_id(self) -> str:
        return self._state.id

    # ─────────────────────────── 生命周期 ───────────────────────────

    async def start(self) -> None:
        await self._send(ev.session_created(self._state.to_dict()))
        if self._cfg.vad.partial_enabled:
            self._partial_task = asyncio.create_task(self._partial_loop())
        log.info("[asr] 会话开始: id=%s, remote=%s, model=%s, 采样率=%d→%d, vad=%s",
                 self._state.id, self._remote, self._state.model, self._state.input_sample_rate,
                 self._state.transcribe_sample_rate, self._cfg.vad.provider)

    async def close(self, reason: str) -> None:
        if self._finished:
            return
        self._finished = True
        if self._partial_task is not None:
            self._partial_task.cancel()
        for task in self._tasks:
            task.cancel()
        for task in ([self._partial_task] if self._partial_task else []) + self._tasks:
            if task is not None:
                # 上面已对这些任务显式 cancel()，await 时必然抛 CancelledError；
                # 而 CancelledError 在 Py3.8+ 继承自 BaseException 而非 Exception，
                # 故须一并抑制，否则正常断连时会冒泡到 ASGI 层打出
                # "Exception in ASGI application" 的 CancelledError 堆栈（噪声，非故障）。
                with contextlib.suppress(asyncio.CancelledError, Exception):
                    await task
        self._vad.close()
        log.info("[asr] 会话结束: id=%s, reason=%s", self._state.id, reason)

    # ─────────────────────────── 事件分发 ───────────────────────────

    async def handle_event(self, payload: Dict[str, Any]) -> None:
        event_type = payload.get("type")
        if not isinstance(event_type, str) or not event_type:
            return
        if event_type == ev.SESSION_UPDATE:
            await self._on_session_update(payload.get("session"))
        elif event_type == ev.AUDIO_APPEND:
            await self._on_audio_append(payload)
        elif event_type == ev.AUDIO_COMMIT:
            await self._on_audio_commit()
        elif event_type == ev.AUDIO_CLEAR:
            self._vad.reset()
            self._last_partial_len = 0
        elif event_type == ev.SESSION_FINISH:
            await self._on_session_finish()
        else:
            log.debug("[asr] 忽略未知客户端事件: %s", event_type)

    async def _on_session_update(self, session: Any) -> None:
        """合并 session.update：只认协议已知字段，未知字段忽略。

        DashScope SDK 的 ``OmniRealtimeConfig`` 会把采样率/语种/VAD 参数下发到 session 体，
        这里做防御式解析（多种可能的键名），解析不到则保留配置默认值。
        """
        if isinstance(session, dict):
            transcription = session.get("input_audio_transcription")
            transcription = transcription if isinstance(transcription, dict) else {}
            # 采样率：优先 session 顶层，其次 transcription 内
            rate = _first_int(
                session.get("input_sample_rate"),
                transcription.get("input_sample_rate"),
                transcription.get("sample_rate"),
            )
            if rate and rate in (8000, 16000, 22050, 24000, 44100, 48000):
                if rate != self._state.input_sample_rate:
                    self._rebuild_vad(rate)
            language = session.get("language") or transcription.get("language")
            if isinstance(language, str) and language.strip():
                self._state.language = language.strip()
            corpus = session.get("corpus_text") or transcription.get("corpus_text") or transcription.get("context")
            if isinstance(corpus, str) and corpus.strip():
                self._state.corpus_text = corpus.strip()
            td = session.get("turn_detection")
            if isinstance(td, dict):
                self._state.turn_detection = _parse_turn_detection(td, self._state.turn_detection)
                self._vad.update_params(self._state.turn_detection)
        await self._send(ev.session_updated(self._state.to_dict()))
        log.debug("[asr] session.update 已合并: id=%s, 采样率=%d, language=%s, vad=%s",
                  self._state.id, self._state.input_sample_rate, self._state.language,
                  self._state.turn_detection.to_dict())

    def _rebuild_vad(self, sample_rate: int) -> None:
        """输入采样率变化时重建 VAD（检测器按采样率进程共享）"""
        self._state.input_sample_rate = sample_rate
        detector = create_shared_detector(
            sample_rate=sample_rate,
            provider=self._cfg.vad.provider,
            threshold=self._state.turn_detection.threshold,
            device=self._cfg.vad.device,
            energy_threshold=self._cfg.vad.energy_threshold,
        )
        self._vad = TurnDetector(
            detector=detector,
            sample_rate=sample_rate,
            params=self._state.turn_detection,
            min_speech_ms=self._cfg.vad.min_speech_ms,
            max_utterance_ms=self._cfg.vad.max_utterance_ms,
        )
        log.info("[asr] 输入采样率变更为 %d, 已重建 VAD: id=%s", sample_rate, self._state.id)

    async def _on_audio_append(self, payload: Dict[str, Any]) -> None:
        # DashScope SDK 用 audio 字段；OpenAI Realtime 风格用 delta。两者都兼容。
        raw = payload.get("audio") or payload.get("delta")
        pcm = audio_util.b64_decode(raw) if isinstance(raw, str) else b""
        if not pcm:
            return
        # VAD 帧推理放线程池，避免阻塞事件循环（TurnDetector 非线程安全，读循环串行 await 保证不并发）
        events = await self._loop.run_in_executor(self._executor, self._vad.feed, pcm)
        for evt in events:
            if evt.kind == "start":
                self._item_id = ev.new_item_id()
                self._last_partial_len = 0
                await self._send(ev.speech_started(self._item_id, evt.at_ms))
            elif evt.kind == "stop" and evt.pcm:
                await self._send(ev.speech_stopped(self._item_id, evt.at_ms))
                self._spawn_final(evt.pcm, self._item_id)

    async def _on_audio_commit(self) -> None:
        """手动 commit（enableTurnDetection=false 或框架显式提交）：把当前进行中的语音段立即转写"""
        pcm = self._vad.current_speech()
        self._vad.reset()
        self._last_partial_len = 0
        if pcm:
            self._spawn_final(pcm, self._item_id)

    async def _on_session_finish(self) -> None:
        """Java 侧 endSessionAsync()：冲刷进行中的语音段后回 session.finished。

        ⚠ **不主动关闭连接**：``DashScopeQwenAsrClient`` 在构造时建立一次连接、跨多次
        ``process()`` 复用，每轮结束都调用 ``endSessionAsync()`` 并等待 ``session.finished``
        排空残留事件。若此处关连接，下一轮 process() 会因连接已断而失败。连接仅在 Java 侧
        ``close()``（通话挂机）真正断开 WebSocket 时由读循环回收。
        """
        pcm = self._vad.current_speech()
        self._vad.reset()
        self._last_partial_len = 0
        if pcm:
            await self._finalize(pcm, self._item_id)
        # 等待可能仍在途的整句转写任务收尾，避免 completed 漏发
        for task in list(self._tasks):
            if not task.done():
                with contextlib.suppress(Exception):
                    await asyncio.wait_for(asyncio.shield(task), timeout=self._cfg.asr.timeout_ms / 1000.0)
        await self._send(ev.session_finished())
        log.info("[asr] session.finish 已处理, 连接保持以待复用: id=%s", self._state.id)

    # ─────────────────────────── 转写 ───────────────────────────

    def _spawn_final(self, pcm: bytes, item_id: str) -> None:
        task = asyncio.create_task(self._finalize(pcm, item_id))
        self._tasks.append(task)
        task.add_done_callback(lambda t: _discard(self._tasks, t))

    async def _finalize(self, pcm: bytes, item_id: str) -> None:
        """整句转写并下发 completed（串行化，避免与中间预览重叠）"""
        self._final_inflight = True
        try:
            async with self._transcribe_lock:
                transcript = await self._run_transcription(pcm, preview=False, item_id=item_id)
            await self._send(ev.audio_committed(item_id))
            await self._send(ev.transcription_completed(item_id, transcript))
            log.info("[asr] 识别完成: id=%s, item=%s, 时长=%.0fms, 结果=%r",
                     self._state.id, item_id, audio_util.duration_ms(pcm, self._state.input_sample_rate), transcript)
        except asyncio.CancelledError:
            raise
        except BackendError as exc:
            log.error("[asr] 转写后端失败: id=%s, %s", self._state.id, exc)
            await self._send(ev.transcription_failed(item_id, str(exc)))
        except Exception as exc:  # noqa: BLE001 - 单句失败不得中断整通电话
            log.exception("[asr] 转写异常: id=%s", self._state.id)
            await self._send(ev.transcription_failed(item_id, f"transcribe error: {exc}"))
        finally:
            self._final_inflight = False

    async def _run_transcription(self, pcm: bytes, preview: bool, item_id: str) -> str:
        """调用后端转写：先重采样到模型速率，再流式累加文本增量。

        preview=True 时为中间预览，边到边下发 ``.text``（stash）；preview=False 为整句，
        到齐后统一清洗并返回完整文本。超时由 ``asr.timeout_ms`` 控制。
        """
        # Qwen3-ASR 内部按 16kHz 提特征，上行 8kHz 电话音频需先升采样再封装 WAV
        model_pcm = audio_util.resample(pcm, self._state.input_sample_rate, self._state.transcribe_sample_rate)
        timeout_s = self._cfg.asr.timeout_ms / 1000.0
        collected: List[str] = []

        async def _stream() -> None:
            async for delta in self._backend.transcribe_stream(
                model_pcm, self._state.transcribe_sample_rate, self._state.language, self._state.corpus_text
            ):
                if not delta:
                    continue
                cleaned = strip_rich_tokens(delta)
                collected.append(cleaned)
                # 中间预览：把当前累计文本作为 stash 下发，供 Java 打断检测
                if preview and cleaned:
                    await self._send(ev.transcription_text(item_id, text="", stash=_join(collected)))

        try:
            await asyncio.wait_for(_stream(), timeout=timeout_s)
        except asyncio.TimeoutError:
            if preview:
                return ""
            raise BackendError(f"转写超时(>{timeout_s:.1f}s)")
        return clean_transcript(_join(collected), self._cfg.backend.strip_language_tag)

    async def _partial_loop(self) -> None:
        """中间预览循环：说话过程中每 partial_interval_ms 对进行中的语音段做一次快速转写。

        只在真正说话、且语音段较上次预览有增长、且没有整句转写在途时触发，尽量降低 GPU 压力。
        """
        interval = max(0.2, self._cfg.vad.partial_interval_ms / 1000.0)
        try:
            while not self._finished:
                await asyncio.sleep(interval)
                if self._final_inflight or not self._vad.speaking:
                    continue
                pcm = self._vad.current_speech()
                if len(pcm) <= self._last_partial_len:
                    continue
                self._last_partial_len = len(pcm)
                # 太短的片段不预览，避免频繁无效请求
                if audio_util.duration_ms(pcm, self._state.input_sample_rate) < 400:
                    continue
                async with self._transcribe_lock:
                    if self._final_inflight or not self._vad.speaking:
                        continue
                    with contextlib.suppress(Exception):
                        await self._run_transcription(pcm, preview=True, item_id=self._item_id)
        except asyncio.CancelledError:
            raise
        except Exception:  # noqa: BLE001 - 预览失败不得影响主链路
            log.debug("[asr] 中间预览循环退出: id=%s", self._state.id)


def _join(parts: List[str]) -> str:
    return clean_transcript("".join(parts), strip_language_tag=False)


def _discard(tasks: List[asyncio.Task], task: asyncio.Task) -> None:
    with contextlib.suppress(ValueError):
        tasks.remove(task)


def _first_int(*values: Any) -> Optional[int]:
    for value in values:
        try:
            if value is not None:
                return int(value)
        except (TypeError, ValueError):
            continue
    return None


def _parse_turn_detection(raw: Dict[str, Any], fallback: TurnDetection) -> TurnDetection:
    return TurnDetection(
        threshold=_as_float(raw.get("threshold"), fallback.threshold),
        silence_duration_ms=_as_int(raw.get("silence_duration_ms"), fallback.silence_duration_ms),
        prefix_padding_ms=_as_int(raw.get("prefix_padding_ms"), fallback.prefix_padding_ms),
    )


def _as_float(value: Any, default: float) -> float:
    try:
        return float(value) if value is not None else default
    except (TypeError, ValueError):
        return default


def _as_int(value: Any, default: int) -> int:
    try:
        return int(value) if value is not None else default
    except (TypeError, ValueError):
        return default
