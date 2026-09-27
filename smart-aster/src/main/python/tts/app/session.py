"""会话编排：一条 WebSocket 连接的完整语音合成生命周期。

职责：
    * 接收 Java 侧 ``session.update`` 下发的音色/采样率/语速/音量等参数；
    * 缓冲 ``input_text_buffer.append`` 的文本，``input_text_buffer.commit`` 时触发合成；
    * 调用 Qwen3-TTS 后端合成 → 重采样到 Java 请求速率 → 施加音量增益 → 切片，
      逐帧下发 ``response.audio.delta``（``delta`` = Base64 裸 PCM），最后 ``response.done``；
    * ``session.finish`` 时排空在途合成后回 ``session.finished``。

线程模型：读循环串行分发事件；每次合成放到独立后台任务并用锁串行化（Java 侧本就一次一个请求），
断连时统一取消。合成是异步 HTTP，不阻塞读循环，故合成过程中仍能接收 ``session.finish`` / 断开。
"""

from __future__ import annotations

import asyncio
import contextlib
import logging
import re
from dataclasses import dataclass, field
from typing import Any, Awaitable, Callable, Dict, Optional

from . import audio as audio_util
from . import protocol as ev
from .backend import BackendError, TtsBackend
from .config import AdapterConfig

log = logging.getLogger("tts.session")

Sender = Callable[[Dict[str, Any]], Awaitable[None]]

# 从 response_format（如 "pcm_24000hz_mono_16bit"）里抽取采样率
_RATE_IN_FORMAT = re.compile(r"(\d{3,6})\s*hz", re.IGNORECASE)
_VALID_RATES = (8000, 16000, 22050, 24000, 44100, 48000)


@dataclass
class SessionState:
    """单连接会话状态（协议视角，对齐 QwenTtsRealtimeConfig）"""

    id: str
    model: str
    voice: str
    # Java 侧固定用 commit 模式（显式 commit 触发单次合成，支持同会话多次合成）
    mode: str = "commit"
    # 输出采样率：Java 请求什么就下发什么（电话默认 8000），须与框架 getSampleRate() 一致
    output_sample_rate: int = 8000
    audio_format: str = "pcm"
    speech_rate: float = 1.0
    volume: float = 50.0
    pitch_rate: float = 1.0
    language: str = "Auto"
    instructions: str = ""
    created_at: int = field(default_factory=ev.now_ms)

    @classmethod
    def create(cls, model: Optional[str], cfg: AdapterConfig) -> "SessionState":
        return cls(
            id=ev.new_session_id(),
            model=model or cfg.model.default_model,
            voice=cfg.model.default_voice,
            output_sample_rate=cfg.model.output_sample_rate,
            language=cfg.model.language or "Auto",
            instructions=cfg.model.instructions or "",
        )

    def to_dict(self) -> Dict[str, Any]:
        """渲染协议会话对象（session.created / session.updated 复用）。

        同时给出 ``sample_rate``+``format`` 与 ``response_format`` 两种表述，兼容不同 SDK 版本读取路径。
        """
        return {
            "id": self.id,
            "object": "realtime.session",
            "created_at": self.created_at // 1000,
            "model": self.model,
            "mode": self.mode,
            "voice": self.voice,
            "sample_rate": self.output_sample_rate,
            "format": self.audio_format,
            "response_format": self._response_format(),
            # 官方 Qwen-TTS Realtime 协议语种字段名为 language_type（session.updated 回带）
            "language_type": self.language,
            "speech_rate": self.speech_rate,
            "volume": self.volume,
            "pitch_rate": self.pitch_rate,
        }

    def _response_format(self) -> str:
        if self.output_sample_rate == 24000:
            return "pcm_24000hz_mono_16bit"
        return f"pcm_{self.output_sample_rate}hz_mono_16bit"


class TtsSession:
    """一条连接的合成会话"""

    def __init__(self, cfg: AdapterConfig, backend: TtsBackend, state: SessionState,
                 sender: Sender, remote: str) -> None:
        self._cfg = cfg
        self._backend = backend
        self._state = state
        self._send = sender
        self._remote = remote

        self._text_buffer: list[str] = []
        self._finished = False
        self.finish_requested = False
        # 串行化合成：Java 侧一次一个请求，这里再加一道锁确保 delta 不交错
        self._synth_lock = asyncio.Lock()
        self._task: Optional[asyncio.Task] = None
        self._pitch_warned = False

    @property
    def session_id(self) -> str:
        return self._state.id

    # ─────────────────────────── 生命周期 ───────────────────────────

    async def start(self) -> None:
        await self._send(ev.session_created(self._state.to_dict()))
        log.info("[tts] 会话开始: id=%s, remote=%s, model=%s, voice=%s, 输出采样率=%d(上游%d)",
                 self._state.id, self._remote, self._state.model, self._state.voice,
                 self._state.output_sample_rate, self._backend.sample_rate)

    async def close(self, reason: str) -> None:
        if self._finished:
            return
        self._finished = True
        if self._task is not None and not self._task.done():
            self._task.cancel()
            with contextlib.suppress(Exception):
                await self._task
        log.info("[tts] 会话结束: id=%s, reason=%s", self._state.id, reason)

    # ─────────────────────────── 事件分发 ───────────────────────────

    async def handle_event(self, payload: Dict[str, Any]) -> None:
        event_type = payload.get("type")
        if not isinstance(event_type, str) or not event_type:
            return
        if event_type == ev.SESSION_UPDATE:
            await self._on_session_update(payload.get("session"))
        elif event_type == ev.TEXT_APPEND:
            self._on_text_append(payload)
        elif event_type == ev.TEXT_CLEAR:
            self._text_buffer.clear()
            await self._send(ev.text_cleared())
        elif event_type == ev.TEXT_COMMIT:
            await self._on_commit()
        elif event_type == ev.SESSION_FINISH:
            await self._on_session_finish()
        else:
            log.debug("[tts] 忽略未知客户端事件: %s", event_type)

    def _on_text_append(self, payload: Dict[str, Any]) -> None:
        # DashScope SDK 用 text 字段；防御式兼容 delta / input
        text = payload.get("text")
        if not isinstance(text, str):
            text = payload.get("delta") if isinstance(payload.get("delta"), str) else payload.get("input")
        if isinstance(text, str) and text:
            self._text_buffer.append(text)

    async def _on_session_update(self, session: Any) -> None:
        """合并 session.update：只认协议已知字段，未知字段忽略。

        ``QwenTtsRealtimeConfig`` 会把 voice/mode/采样率/语速/音量/语调下发到 session 体，
        这里做防御式解析（多种可能键名），解析不到则保留配置默认值。
        """
        if isinstance(session, dict):
            voice = session.get("voice")
            if isinstance(voice, str) and voice.strip():
                self._state.voice = voice.strip()
            mode = session.get("mode")
            if isinstance(mode, str) and mode.strip():
                self._state.mode = mode.strip()
            rate = self._parse_rate(session)
            if rate:
                self._state.output_sample_rate = rate
            fmt = session.get("format") or session.get("audio_format")
            if isinstance(fmt, str) and fmt.strip():
                self._state.audio_format = fmt.strip().lower()
            self._state.speech_rate = _as_float(session.get("speech_rate"), self._state.speech_rate)
            self._state.volume = _as_float(session.get("volume"), self._state.volume)
            self._state.pitch_rate = _as_float(session.get("pitch_rate"), self._state.pitch_rate)
            # 官方字段名为 language_type，兼容 language 别名
            language = session.get("language_type") or session.get("language")
            if isinstance(language, str) and language.strip():
                self._state.language = language.strip()
        await self._send(ev.session_updated(self._state.to_dict()))
        log.info("[tts] session.update 已合并: id=%s, voice=%s, mode=%s, 输出采样率=%d, 语速=%.2f, 音量=%.0f",
                 self._state.id, self._state.voice, self._state.mode,
                 self._state.output_sample_rate, self._state.speech_rate, self._state.volume)

    def _parse_rate(self, session: Dict[str, Any]) -> Optional[int]:
        """从 session.update 解析输出采样率：优先 sample_rate，其次从 response_format 抽取。

        Java 侧 ``buildSessionConfig``：sampleRate==24000 时只下发 ``response_format=PCM_24000HZ_MONO_16BIT``，
        否则下发 ``sample_rate``+``format=pcm``，故两种来源都要认。
        """
        rate = _first_int(session.get("sample_rate"), session.get("output_sample_rate"))
        if rate in _VALID_RATES:
            return rate
        rf = session.get("response_format")
        if isinstance(rf, str):
            m = _RATE_IN_FORMAT.search(rf)
            if m:
                parsed = int(m.group(1))
                if parsed in _VALID_RATES:
                    return parsed
        return None

    async def _on_commit(self) -> None:
        """``commit()``：把已缓冲文本作为一次合成触发（不结束会话，支持同会话多次合成）"""
        text = "".join(self._text_buffer).strip()
        self._text_buffer.clear()
        item_id = ev.new_item_id()
        await self._send(ev.text_committed(item_id))
        # 后台任务执行合成，读循环不阻塞（合成期间仍可接收 session.finish / 断开）
        self._task = asyncio.create_task(self._synthesize_guarded(text, item_id))

    async def _on_session_finish(self) -> None:
        """Java 侧 ``finish()``（close() 前调用）：排空在途合成后回 session.finished。

        与 ASR 一致，**不主动关闭连接**——由 Java 侧随后的 ``close()`` 真正断开 WebSocket，
        读循环据此回收资源。若在途合成未收尾就断开，会丢掉尾音。
        """
        # finish 语义：若还有未 commit 的残留文本，先合成掉（对齐 Qwen-TTS server_commit 行为）
        residual = "".join(self._text_buffer).strip()
        self._text_buffer.clear()
        if residual:
            await self._synthesize_guarded(residual, ev.new_item_id())
        if self._task is not None and not self._task.done():
            with contextlib.suppress(Exception):
                await asyncio.wait_for(asyncio.shield(self._task), timeout=self._cfg.tts.timeout_ms / 1000.0)
        await self._send(ev.session_finished())
        log.info("[tts] session.finish 已处理, 连接保持待 Java close(): id=%s", self._state.id)

    # ─────────────────────────── 合成 ───────────────────────────

    async def _synthesize_guarded(self, text: str, item_id: str) -> None:
        async with self._synth_lock:
            await self._synthesize(text, item_id)

    async def _synthesize(self, text: str, item_id: str) -> None:
        """执行一次合成并下发完整响应事件序列（response.created → audio.delta* → response.done）"""
        response_id = ev.new_response_id()
        out_rate = self._state.output_sample_rate
        await self._send(ev.response_created(response_id, self._state.id))
        await self._send(ev.response_output_item_added(response_id, item_id))
        await self._send(ev.response_content_part_added(response_id, item_id))

        if not text:
            # 空文本：直接以空响应收尾，确保 Java 侧 completionLatch 能 countDown
            log.warning("[tts] commit 时文本为空, 下发空响应: id=%s", self._state.id)
            await self._finish_response(response_id, item_id, 0)
            return

        voice = self._resolve_voice(self._state.voice)
        speed = self._resolve_speed(self._state.speech_rate)
        gain = audio_util.volume_to_gain(self._state.volume) if self._cfg.backend.apply_volume else 1.0
        self._warn_pitch_once()

        resampler = audio_util.StreamResampler(self._backend.sample_rate, out_rate)
        chunk_bytes = max(audio_util.SAMPLE_WIDTH, audio_util.bytes_for_ms(self._cfg.tts.chunk_ms, out_rate))
        pending = bytearray()
        stats = {"bytes": 0, "deltas": 0}

        async def emit(pcm: bytes) -> None:
            if not pcm:
                return
            stats["bytes"] += len(pcm)
            stats["deltas"] += 1
            await self._send(ev.response_audio_delta(response_id, item_id, audio_util.b64_encode(pcm)))
            if self._cfg.tts.pace_realtime:
                await asyncio.sleep(audio_util.duration_ms(pcm, out_rate) / 1000.0)

        async def run_stream() -> None:
            async for raw in self._backend.synthesize_stream(
                text, voice=voice, speed=speed,
                language=self._state.language, instructions=self._state.instructions,
            ):
                if self._finished:
                    break
                resampled = resampler.push(raw)
                if gain != 1.0:
                    resampled = audio_util.apply_gain(resampled, gain)
                pending.extend(resampled)
                while len(pending) >= chunk_bytes:
                    piece = bytes(pending[:chunk_bytes])
                    del pending[:chunk_bytes]
                    await emit(piece)
            # 冲刷重采样器内部状态与不足一片的尾巴
            tail = resampler.flush()
            if gain != 1.0:
                tail = audio_util.apply_gain(tail, gain)
            pending.extend(tail)
            if pending:
                await emit(bytes(pending))
                pending.clear()

        try:
            await asyncio.wait_for(run_stream(), timeout=self._cfg.tts.timeout_ms / 1000.0)
            audio_ms = int(stats["bytes"] / audio_util.SAMPLE_WIDTH * 1000.0 / out_rate) if out_rate else 0
            await self._finish_response(response_id, item_id, audio_ms)
            log.info("[tts] 合成完成: id=%s, 文本=%r, 音色=%s, 输出=%dHz, 音频=%.0fms/%d帧/%d字节",
                     self._state.id, text[:24], voice, out_rate, audio_ms, stats["deltas"], stats["bytes"])
        except asyncio.CancelledError:
            log.info("[tts] 合成被取消(连接关闭/打断): id=%s, 已下发=%d帧", self._state.id, stats["deltas"])
            raise
        except BackendError as exc:
            log.error("[tts] 合成后端失败: id=%s, %s", self._state.id, exc)
            await self._send(ev.error("backend_error", str(exc)))
        except asyncio.TimeoutError:
            log.error("[tts] 合成超时(>%dms): id=%s", self._cfg.tts.timeout_ms, self._state.id)
            await self._send(ev.error("timeout", f"synthesis timeout > {self._cfg.tts.timeout_ms}ms"))
        except Exception as exc:  # noqa: BLE001 - 单次合成失败不得中断整通电话
            log.exception("[tts] 合成异常: id=%s", self._state.id)
            await self._send(ev.error("internal_error", f"synthesis error: {exc}"))

    async def _finish_response(self, response_id: str, item_id: str, audio_ms: int) -> None:
        """下发响应收尾事件序列，``response.done`` 是 Java 侧 countDown 的关键"""
        await self._send(ev.response_audio_done(response_id, item_id))
        await self._send(ev.response_content_part_done(response_id, item_id))
        await self._send(ev.response_output_item_done(response_id, item_id))
        await self._send(ev.response_done(response_id, self._state.id, audio_ms))

    # ─────────────────────────── 参数解析 ───────────────────────────

    def _resolve_voice(self, voice: str) -> str:
        """把 Java 侧（百炼）音色名映射为内网 Qwen3-TTS 音色名。

        百炼 Qwen-TTS 音色如 Cherry/Ethan，Qwen3-TTS CustomVoice 内置音色如 Vivian/Ryan，
        二者不同名——经 ``model.voice_map`` 映射（大小写不敏感）；未配置映射则原样透传，
        仍为空时回退到 ``model.default_voice``。
        """
        v = (voice or "").strip()
        if not v:
            return self._cfg.model.default_voice
        vmap = self._cfg.model.voice_map or {}
        if v in vmap:
            return vmap[v]
        for key, val in vmap.items():
            if key.lower() == v.lower():
                return val
        return v

    def _resolve_speed(self, speech_rate: float) -> float:
        """把 Java 的 speechRate(0.5~2.0) 映射为上游 speed(0.25~4.0)，并夹到合法区间"""
        rate = speech_rate if speech_rate and speech_rate > 0 else self._cfg.backend.speed
        if not rate or rate <= 0:
            return 1.0
        return max(0.25, min(4.0, float(rate)))

    def _warn_pitch_once(self) -> None:
        """pitchRate 无上游支持（Qwen3-TTS REST/SSE 均无 pitch 参数），仅告警一次避免刷屏"""
        if self._pitch_warned or self._cfg.backend.apply_pitch:
            return
        if abs(self._state.pitch_rate - 1.0) > 1e-3:
            log.warning("[tts] 上游不支持语调(pitchRate=%.2f)，已忽略；如需变调请在模型侧或使用支持的后端",
                        self._state.pitch_rate)
        self._pitch_warned = True


# ─────────────────────────── 工具 ───────────────────────────


def _first_int(*values: Any) -> Optional[int]:
    for value in values:
        try:
            if value is not None:
                return int(value)
        except (TypeError, ValueError):
            continue
    return None


def _as_float(value: Any, default: float) -> float:
    try:
        return float(value) if value is not None else default
    except (TypeError, ValueError):
        return default
