"""服务端 VAD：帧级语音概率引擎 + 轮次聚合器。

Java 侧强依赖 ``input_audio_buffer.speech_started`` / ``speech_stopped``：

* ``speech_started`` 是打断（Barge-in）的唯一触发点（``RealtimeCallSession.handleUserSpeechStarted``）；
* ``speech_stopped`` 置位 ``autoResponsePending``，是"自动应答在途"竞态窗口的起点；
* 静默监控（idleTick）依赖这两个事件刷新活跃时间。

因此本模块的目标是**低延迟、不误触发**：起说确认窗口默认 2 帧（≈64ms），
断句静音时长与阈值由 ``session.update.turn_detection`` 逐会话下发覆盖。
"""

from __future__ import annotations

import abc
import collections
import logging
import threading
from dataclasses import dataclass
from typing import Deque, Dict, List, Optional, Tuple

import numpy as np

from ..audio import SAMPLE_WIDTH, bytes_for_ms, pcm_to_float32, rms
from ..protocol.session_model import TurnDetection

log = logging.getLogger("v3ws.vad")


@dataclass
class VadEvent:
    """轮次事件

    ``kind`` 为 ``start`` / ``stop``；``stop`` 事件携带完整一句话 PCM
    （含 prefix_padding 前置补白，已裁掉尾部静音），``at_ms`` 为连接内累计音频时间轴位置。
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
        """会话级复位（部分引擎内部维护滑窗状态）"""

    def close(self) -> None:
        """释放模型资源"""


class SileroDetector(SpeechDetector):
    """Silero VAD v5（推荐）：16kHz 下窗口固定 512 采样点

    依赖 ``silero-vad`` 与 ``torch``（或 ``onnxruntime``）；模型已随 wheel 打包，内网可用。
    """

    name = "silero"

    def __init__(self, sample_rate: int = 16000, use_onnx: bool = True, device: str = "cpu") -> None:
        if sample_rate != 16000:
            raise ValueError(f"Silero VAD 仅支持 16kHz, 当前={sample_rate}")
        super().__init__(sample_rate, 512)
        import torch  # 延迟导入：未安装时由工厂回退到其他引擎
        from silero_vad import load_silero_vad

        if device not in ("", "cpu"):
            log.info("[v3ws] Silero VAD 固定运行在 CPU（32ms 窗口推理开销极低）, 忽略 device=%s", device)
        self._torch = torch
        try:
            model = load_silero_vad(onnx=use_onnx)
        except TypeError:
            # 兼容旧版签名 load_silero_vad(use_onnx=...)
            model = load_silero_vad(use_onnx=use_onnx)  # type: ignore[call-arg]
        self._model = model
        self._model.eval()
        # 可重入锁：prob() 内部复用 reset()，且模型实例在进程内被多会话共享
        self._lock = threading.RLock()
        log.info("[v3ws] Silero VAD 已加载, onnx=%s, window=%d samples", use_onnx, self.window_samples)

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        tensor = self._torch.from_numpy(np.ascontiguousarray(frame, dtype=np.float32))
        # 共享模型实例：串行推理避免 ONNX Runtime 会话并发写入；每帧前复位隐状态，
        # 使输出只依赖当前帧，杜绝多会话间的状态串扰。帧间平滑交由 TurnDetector
        # 的起说确认窗口与静音累计负责，判定效果不受影响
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
    """WebRTC VAD（轻量回退）：16kHz 下窗口 480 采样点（30ms）"""

    name = "webrtc"

    def __init__(self, sample_rate: int = 16000, threshold: float = 0.5) -> None:
        if sample_rate not in (8000, 16000, 32000, 48000):
            raise ValueError(f"WebRTC VAD 不支持采样率 {sample_rate}")
        super().__init__(sample_rate, int(sample_rate * 0.03))
        import webrtcvad  # 延迟导入

        self._vad = webrtcvad.Vad(self._aggressiveness(threshold))

    @staticmethod
    def _aggressiveness(threshold: float) -> int:
        """协议阈值 → WebRTC 激进度（0 最宽松，3 最严格）"""
        if threshold >= 0.7:
            return 0
        if threshold >= 0.5:
            return 1
        if threshold >= 0.35:
            return 2
        return 3

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        pcm = (np.clip(frame, -1.0, 1.0) * 32767.0).astype("<i2").tobytes()
        return 1.0 if self._vad.is_speech(pcm, self.sample_rate) else 0.0


class EnergyDetector(SpeechDetector):
    """能量门限（零依赖兜底）：仅建议在无 GPU/无 torch 的联调环境使用"""

    name = "energy"

    def __init__(self, sample_rate: int = 16000, window_ms: int = 32, energy_threshold: int = 420) -> None:
        super().__init__(sample_rate, max(1, int(sample_rate * window_ms / 1000)))
        self._energy_threshold = energy_threshold

    def prob(self, frame: np.ndarray, threshold: float) -> float:
        pcm = (np.clip(frame, -1.0, 1.0) * 32767.0).astype("<i2").tobytes()
        level = rms(pcm)
        # 归一到 [0, 1]：以 4 倍门限为满量程，便于沿用协议 threshold 语义
        return float(min(1.0, level / max(1.0, self._energy_threshold * 4.0)))


def create_detector(sample_rate: int, provider: str, threshold: float, device: str = "cpu",
                    energy_threshold: int = 420) -> SpeechDetector:
    """按 ``auto → silero → webrtc → energy`` 顺序探测可用引擎"""
    order = ["silero", "webrtc", "energy"] if provider in ("auto", "") else [provider]
    last_error: Optional[BaseException] = None
    for name in order:
        try:
            if name == "silero":
                return SileroDetector(sample_rate=sample_rate, use_onnx=True, device=device)
            if name == "webrtc":
                return WebRtcDetector(sample_rate=sample_rate, threshold=threshold)
            if name == "energy":
                return EnergyDetector(sample_rate=sample_rate, energy_threshold=energy_threshold)
            raise ValueError(f"未知 VAD 引擎: {name}")
        except Exception as exc:  # noqa: BLE001 - 逐个引擎降级，最终必有 energy 兜底
            last_error = exc
            log.warning("[v3ws] VAD 引擎 %s 初始化失败, 尝试下一级: %s", name, exc)
    raise RuntimeError(f"无可用 VAD 引擎: {last_error}")


# 进程级共享实例表：多会话复用同一检测器，避免每连接重复加载
# （Silero ONNX 会话单个约数十 MB，32 路并发下按连接独占会吃满内存）
_SHARED_DETECTORS: Dict[Tuple[str, int, str, int], SpeechDetector] = {}
_SHARED_LOCK = threading.Lock()


def create_shared_detector(sample_rate: int, provider: str, threshold: float, device: str = "cpu",
                           energy_threshold: int = 420) -> SpeechDetector:
    """获取（或首次创建）进程共享的检测器实例

    所有内置引擎的 ``prob()`` 均为无状态输出（Silero 每帧复位隐状态、WebRTC/能量逐帧独立判定），
    因此可安全地被多个会话线程复用；``threshold`` 由调用方逐帧传入，不参与实例缓存键。
    """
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

    # 起说确认窗口数：连续 N 帧超阈才判定为真实起说，抑制单帧毛刺导致的误打断
    START_CONFIRM_FRAMES = 2

    def __init__(self, detector: SpeechDetector, sample_rate: int, params: TurnDetection,
                 min_speech_ms: int = 250, max_utterance_ms: int = 30000) -> None:
        self._detector = detector
        self._sample_rate = sample_rate
        self._params = params
        self._min_speech_bytes = bytes_for_ms(min_speech_ms, sample_rate)
        self._max_utterance_bytes = bytes_for_ms(max_utterance_ms, sample_rate)

        self._window_bytes = detector.window_samples * SAMPLE_WIDTH
        self._pending = bytearray()      # 未凑满一窗口的尾料
        self._preroll: Deque[bytes] = collections.deque()
        self._preroll_max_bytes = max(self._window_bytes, bytes_for_ms(params.prefix_padding_ms, sample_rate))

        self._fed_bytes = 0              # 累计上行字节（时间轴基准）
        self._speaking = False
        self._candidate_frames = 0
        self._speech = bytearray()
        self._speech_start_ms = 0
        self._silence_bytes = 0

    # ── 参数热更新（session.update 可覆盖 VAD 参数） ──

    def update_params(self, params: TurnDetection) -> None:
        self._params = params
        self._preroll_max_bytes = max(self._window_bytes, bytes_for_ms(params.prefix_padding_ms, self._sample_rate))
        self._detector.reset()

    @property
    def params(self) -> TurnDetection:
        return self._params

    def reset(self) -> None:
        """复位轮次状态（打断后重开一句、连接复用时调用）"""
        self._pending.clear()
        self._preroll.clear()
        self._speech.clear()
        self._speaking = False
        self._candidate_frames = 0
        self._silence_bytes = 0
        self._detector.reset()

    def close(self) -> None:
        """复位本会话轮次状态

        检测器实例由 ``create_shared_detector`` 在进程内共享，此处**不得**关闭，
        否则会中断其他正在通话的会话；共享实例随进程退出统一释放。
        """
        self.reset()

    # ── 主入口 ──

    def feed(self, pcm: bytes) -> List[VadEvent]:
        """投喂一块 16kHz PCM16，返回本轮产生的事件（可能为空、可能同时含 start 与 stop）"""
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
            log.warning("[v3ws] VAD 单帧推理异常, 按静音处理: %s", exc)
            prob = 0.0

        self._fed_bytes += len(window)
        is_speech = prob >= params.threshold

        if not self._speaking:
            # 未起说：维护前置补白环，超阈连续帧达确认数即发 start
            self._push_preroll(window)
            if not is_speech:
                self._candidate_frames = 0
                return None
            self._candidate_frames += 1
            if self._candidate_frames < self.START_CONFIRM_FRAMES:
                return None
            self._speaking = True
            self._candidate_frames = 0
            self._silence_bytes = 0
            self._speech = bytearray()
            # 前置补白回填，避免吃掉用户第一个字（协议 prefix_padding_ms 语义）
            for chunk in self._preroll:
                self._speech.extend(chunk)
            self._preroll.clear()
            self._speech.extend(window)
            self._speech_start_ms = self._ms(self._fed_bytes - len(self._speech))
            return VadEvent(kind="start", at_ms=self._speech_start_ms)

        # 已在说话：累积音频，静音累计达阈值即断句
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
            log.debug("[v3ws] 语音段过短(%d ms), 按噪声丢弃", int(len(utterance) / SAMPLE_WIDTH * 1000 / self._sample_rate))
            return None
        return VadEvent(kind="stop", at_ms=end_ms, pcm=utterance)

    def _take_utterance(self, forced: bool) -> bytes:
        """取出本轮语音：裁掉尾部静音（强制断句时保留全部）"""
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

    @property
    def fed_ms(self) -> int:
        """已投喂的上行音频时长（诊断用）"""
        return self._ms(self._fed_bytes)
