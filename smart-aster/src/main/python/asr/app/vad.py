"""服务端 VAD：帧级语音概率引擎 + 轮次聚合器。

Java 侧 ``DashScopeQwenAsrClient`` 以 ``enableTurnDetection=true`` 连接，**强依赖服务端断句**：
它并不主动 ``commit``，而是等待服务端在检测到一句话结束后回
``conversation.item.input_audio_transcription.completed``。因此本模块负责：

* 从连续上行的 PCM 流里切出一句句语音（起说确认 + 静音断句）；
* ``speech_started``：起说触发点（Java 侧用于打断/计时）；
* ``stop``：一句话结束，携带完整 PCM，交给 Qwen3-ASR 转写。

设计目标是**低延迟、不误触发**：起说需累计到 ``min_speech_ms`` 的持续超阈语音才确认，
从源头杜绝短毛刺/线路噪声触发的空识别。引擎按 ``silero → webrtc → energy`` 三级回退，
纯 CPU 内网机器推荐 webrtc（数十 KB、无编译依赖）。
"""

from __future__ import annotations

import abc
import collections
import logging
import threading
from dataclasses import dataclass
from typing import Deque, Dict, List, Optional, Tuple

import numpy as np

from .audio import SAMPLE_WIDTH, bytes_for_ms, pcm_to_float32, rms

log = logging.getLogger("asr.vad")


@dataclass
class TurnDetection:
    """断句参数（session.update 可逐会话覆盖，未下发时取配置默认值）"""

    threshold: float = 0.3
    silence_duration_ms: int = 800
    prefix_padding_ms: int = 200

    def to_dict(self) -> Dict[str, object]:
        return {
            "type": "server_vad",
            "threshold": self.threshold,
            "silence_duration_ms": self.silence_duration_ms,
            "prefix_padding_ms": self.prefix_padding_ms,
        }


@dataclass
class VadEvent:
    """轮次事件

    ``kind`` 为 ``start`` / ``stop``；``stop`` 携带完整一句话 PCM（含前置补白、已裁尾部静音），
    ``at_ms`` 为连接内累计音频时间轴位置。
    """

    kind: str
    at_ms: int
    pcm: Optional[bytes] = None


# ─────────────────────────── 帧级检测引擎 ───────────────────────────


class SpeechDetector(abc.ABC):
    """单窗口语音概率检测器（无状态输出，状态由 TurnDetector 聚合）"""

    name = "abstract"

    def __init__(self, sample_rate: int, window_samples: int) -> None:
        self.sample_rate = sample_rate
        self.window_samples = window_samples

    @abc.abstractmethod
    def prob(self, frame: np.ndarray, threshold: float) -> float:
        """返回 [0, 1] 语音概率；二值引擎返回 0.0 / 1.0"""

    def reset(self) -> None:
        """会话级复位"""

    def close(self) -> None:
        """释放模型资源"""


class SileroDetector(SpeechDetector):
    """Silero VAD v5（精度最佳）：仅支持 16kHz，窗口固定 512 采样点"""

    name = "silero"

    def __init__(self, sample_rate: int = 16000, device: str = "cpu") -> None:
        if sample_rate != 16000:
            raise ValueError(f"Silero VAD 仅支持 16kHz, 当前={sample_rate}")
        super().__init__(sample_rate, 512)
        import torch  # 延迟导入：未安装时由工厂回退到其他引擎
        from silero_vad import load_silero_vad

        self._torch = torch
        try:
            model = load_silero_vad(onnx=True)
        except TypeError:
            model = load_silero_vad(use_onnx=True)  # type: ignore[call-arg]
        self._model = model
        self._model.eval()
        self._lock = threading.RLock()
        log.info("[asr] Silero VAD 已加载, window=%d samples", self.window_samples)

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        tensor = self._torch.from_numpy(np.ascontiguousarray(frame, dtype=np.float32))
        with self._lock:
            self.reset()
            value = self._model(tensor, self.sample_rate)
        return float(value.item())

    def reset(self) -> None:
        with self._lock:
            reset = getattr(self._model, "reset_states", None)
            if callable(reset):
                reset()

    def close(self) -> None:
        self._model = None  # type: ignore[assignment]


class WebRtcDetector(SpeechDetector):
    """WebRTC VAD（轻量回退，内网 CPU 推荐）：30ms 窗口，支持 8/16/32/48kHz"""

    name = "webrtc"

    def __init__(self, sample_rate: int = 16000, threshold: float = 0.5) -> None:
        if sample_rate not in (8000, 16000, 32000, 48000):
            raise ValueError(f"WebRTC VAD 不支持采样率 {sample_rate}")
        super().__init__(sample_rate, int(sample_rate * 0.03))
        import webrtcvad  # 延迟导入

        self._vad = webrtcvad.Vad(self._aggressiveness(threshold))

    @staticmethod
    def _aggressiveness(threshold: float) -> int:
        """协议阈值 → WebRTC 激进度（0 最宽松，3 最严格）：阈值越高越激进地过滤噪声"""
        if threshold >= 0.7:
            return 3
        if threshold >= 0.5:
            return 2
        if threshold >= 0.35:
            return 1
        return 0

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        pcm = (np.clip(frame, -1.0, 1.0) * 32767.0).astype("<i2").tobytes()
        return 1.0 if self._vad.is_speech(pcm, self.sample_rate) else 0.0


class EnergyDetector(SpeechDetector):
    """能量门限（零依赖兜底）：仅建议在无 GPU/无第三方包的联调环境使用"""

    name = "energy"

    def __init__(self, sample_rate: int = 16000, window_ms: int = 30, energy_threshold: int = 420) -> None:
        super().__init__(sample_rate, max(1, int(sample_rate * window_ms / 1000)))
        self._energy_threshold = energy_threshold

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        pcm = (np.clip(frame, -1.0, 1.0) * 32767.0).astype("<i2").tobytes()
        level = rms(pcm)
        return float(min(1.0, level / max(1.0, self._energy_threshold * 4.0)))


def create_detector(sample_rate: int, provider: str, threshold: float, device: str = "cpu",
                    energy_threshold: int = 420) -> SpeechDetector:
    """按 ``auto → silero → webrtc → energy`` 顺序探测可用引擎"""
    order = ["silero", "webrtc", "energy"] if provider in ("auto", "") else [provider]
    last_error: Optional[BaseException] = None
    for name in order:
        try:
            if name == "silero":
                return SileroDetector(sample_rate=sample_rate, device=device)
            if name == "webrtc":
                return WebRtcDetector(sample_rate=sample_rate, threshold=threshold)
            if name == "energy":
                return EnergyDetector(sample_rate=sample_rate, energy_threshold=energy_threshold)
            raise ValueError(f"未知 VAD 引擎: {name}")
        except Exception as exc:  # noqa: BLE001 - 逐个引擎降级，最终必有 energy 兜底
            last_error = exc
            log.warning("[asr] VAD 引擎 %s 初始化失败, 尝试下一级: %s", name, exc)
    raise RuntimeError(f"无可用 VAD 引擎: {last_error}")


# 进程级共享实例表：多会话复用同一检测器，避免每连接重复加载
_SHARED_DETECTORS: Dict[Tuple[str, int, str, int], SpeechDetector] = {}
_SHARED_LOCK = threading.Lock()


def create_shared_detector(sample_rate: int, provider: str, threshold: float, device: str = "cpu",
                           energy_threshold: int = 420) -> SpeechDetector:
    """获取（或首次创建）进程共享的检测器实例（各引擎 prob() 均为无状态输出，可安全复用）"""
    key = ((provider or "auto").strip().lower(), sample_rate, device or "cpu", int(energy_threshold))
    with _SHARED_LOCK:
        cached = _SHARED_DETECTORS.get(key)
        if cached is not None:
            return cached
        detector = create_detector(sample_rate, key[0], threshold, key[2], energy_threshold=key[3])
        _SHARED_DETECTORS[key] = detector
        return detector


# ─────────────────────────── 轮次聚合 ───────────────────────────


class TurnDetector:
    """把帧概率聚合为轮次事件并组装一句话 PCM（每连接一个实例，非线程安全）"""

    START_CONFIRM_FRAMES = 2
    START_GAP_TOLERANCE_FRAMES = 1

    def __init__(self, detector: SpeechDetector, sample_rate: int, params: TurnDetection,
                 min_speech_ms: int = 250, max_utterance_ms: int = 30000) -> None:
        self._detector = detector
        self._sample_rate = sample_rate
        self._params = params
        self._min_speech_bytes = bytes_for_ms(min_speech_ms, sample_rate)
        self._max_utterance_bytes = bytes_for_ms(max_utterance_ms, sample_rate)

        self._window_bytes = detector.window_samples * SAMPLE_WIDTH
        self._window_ms = max(1, int(round(detector.window_samples * 1000 / sample_rate)))
        self._pending = bytearray()
        self._preroll: Deque[bytes] = collections.deque()
        self._preroll_max_bytes = max(self._window_bytes, bytes_for_ms(params.prefix_padding_ms, sample_rate))

        self._start_confirm_frames = self._frames_for_ms(min_speech_ms)

        self._fed_bytes = 0
        self._speaking = False
        self._candidate_frames = 0
        self._candidate_gap = 0
        self._speech = bytearray()
        self._speech_start_ms = 0
        self._silence_bytes = 0

    def _frames_for_ms(self, duration_ms: int) -> int:
        frames = -(-max(0, int(duration_ms)) // self._window_ms)
        return max(self.START_CONFIRM_FRAMES, frames)

    def update_params(self, params: TurnDetection) -> None:
        self._params = params
        self._preroll_max_bytes = max(self._window_bytes, bytes_for_ms(params.prefix_padding_ms, self._sample_rate))
        self._detector.reset()

    @property
    def params(self) -> TurnDetection:
        return self._params

    def reset(self) -> None:
        """复位轮次状态（连接复用、开启新一句时调用）"""
        self._pending.clear()
        self._preroll.clear()
        self._speech.clear()
        self._speaking = False
        self._candidate_frames = 0
        self._candidate_gap = 0
        self._silence_bytes = 0
        self._detector.reset()

    def close(self) -> None:
        """复位本会话轮次状态；检测器实例进程共享，此处不得关闭"""
        self.reset()

    @property
    def speaking(self) -> bool:
        return self._speaking

    def current_speech(self) -> bytes:
        """当前正在进行的语音段（含前置补白），用于中间预览转写；未在说话时返回空"""
        return bytes(self._speech) if self._speaking else b""

    def feed(self, pcm: bytes) -> List[VadEvent]:
        """投喂一块 PCM16，返回本轮产生的事件（可能为空、可能同时含 start 与 stop）"""
        if not pcm:
            return []
        self._pending.extend(pcm)
        out: List[VadEvent] = []
        while len(self._pending) >= self._window_bytes:
            window = bytes(self._pending[: self._window_bytes])
            del self._pending[: self._window_bytes]
            evt = self._feed_window(window)
            if evt is not None:
                out.append(evt)
        return out

    def _feed_window(self, window: bytes) -> Optional[VadEvent]:
        params = self._params
        frame = pcm_to_float32(window)
        try:
            prob = self._detector.prob(frame, params.threshold)
        except Exception as exc:  # noqa: BLE001 - 单帧推理失败不得中断整通电话
            log.warning("[asr] VAD 单帧推理异常, 按静音处理: %s", exc)
            prob = 0.0

        self._fed_bytes += len(window)
        is_speech = prob >= params.threshold

        if not self._speaking:
            self._push_preroll(window)
            if is_speech:
                self._candidate_frames += 1
                self._candidate_gap = 0
            else:
                if self._candidate_frames == 0:
                    return None
                self._candidate_gap += 1
                if self._candidate_gap > self.START_GAP_TOLERANCE_FRAMES:
                    self._candidate_frames = 0
                    self._candidate_gap = 0
                return None
            if self._candidate_frames < self._start_confirm_frames:
                return None
            self._speaking = True
            self._candidate_frames = 0
            self._candidate_gap = 0
            self._silence_bytes = 0
            self._speech = bytearray()
            for chunk in self._preroll:
                self._speech.extend(chunk)
            self._preroll.clear()
            self._speech.extend(window)
            self._speech_start_ms = self._ms(self._fed_bytes - len(self._speech))
            return VadEvent(kind="start", at_ms=self._speech_start_ms)

        self._speech.extend(window)
        if is_speech:
            self._silence_bytes = 0
        else:
            self._silence_bytes += len(window)
        silence_limit = bytes_for_ms(params.silence_duration_ms, self._sample_rate)
        forced = len(self._speech) >= self._max_utterance_bytes
        if self._silence_bytes < silence_limit and not forced:
            return None
        end_ms = self._ms(self._fed_bytes - self._silence_bytes)
        utterance = self._take_utterance(forced)
        self._speaking = False
        self._silence_bytes = 0
        if len(utterance) < self._min_speech_bytes:
            log.debug("[asr] 语音段过短(%d ms), 按噪声丢弃",
                      int(duration_ms_of(utterance, self._sample_rate)))
            return None
        return VadEvent(kind="stop", at_ms=end_ms, pcm=utterance)

    def _take_utterance(self, forced: bool) -> bytes:
        data = bytes(self._speech)
        self._speech.clear()
        if forced or self._silence_bytes <= 0:
            return data
        trim = min(self._silence_bytes, len(data))
        return data[: len(data) - trim]

    def _push_preroll(self, window: bytes) -> None:
        self._preroll.append(window)
        total = sum(len(c) for c in self._preroll)
        while total > self._preroll_max_bytes and len(self._preroll) > 1:
            total -= len(self._preroll.popleft())

    def _ms(self, byte_offset: int) -> int:
        return int(max(byte_offset, 0) / SAMPLE_WIDTH * 1000 / self._sample_rate)


def duration_ms_of(pcm: bytes, sample_rate: int) -> float:
    """一句话 PCM 的时长（毫秒），供日志诊断"""
    if not pcm or sample_rate <= 0:
        return 0.0
    return len(pcm) / SAMPLE_WIDTH * 1000.0 / sample_rate
