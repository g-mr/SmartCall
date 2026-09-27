"""音频工具：Base64、PCM16 与 numpy 互转、重采样、WAV 头剥离、增益、切片、正弦音生成。

采样率约定（与 ``DashScopeProperty.TtsOption`` 一致）：

* 上游 Qwen3-TTS 原生输出 **24kHz / 16bit / 单声道 PCM**（vLLM-Omni Speech API 文档明确）；
* 下行给 Java 的音频须为 Java 请求的采样率（电话场景默认 **8000**，见 ``getSampleRate()``），
  故适配层需把 24kHz 重采样到目标速率；
* Java 框架层自行封装 WAV 容器，因此适配层下发的必须是**裸 PCM**——若上游返回带 RIFF 头的
  WAV，需先剥离头部，否则会与框架层的 WAV 头产生"双重头部"冲突（见 DashScopeQwenTtsClient 注释）。
"""

from __future__ import annotations

import base64
import binascii
import io
import logging
import math
import struct
import wave
from typing import Iterator, List, Optional

import numpy as np

log = logging.getLogger("tts.audio")

SAMPLE_WIDTH = 2  # 16bit

try:  # 高质量重采样（可选依赖）
    import soxr  # type: ignore

    _HAS_SOXR = True
except ImportError:  # pragma: no cover - 取决于运行环境
    soxr = None
    _HAS_SOXR = False

# 重采样实现：auto(有 soxr 就用) / soxr(强制) / linear(强制线性插值)
_RESAMPLE_PROVIDER = "auto"


def configure_resample(provider: str) -> None:
    """设定进程级重采样实现（服务启动时调用一次）"""
    global _RESAMPLE_PROVIDER
    value = (provider or "auto").strip().lower()
    if value not in ("auto", "soxr", "linear"):
        log.warning("[tts] 未知重采样实现 %s, 已回退为 auto", provider)
        value = "auto"
    if value == "soxr" and not _HAS_SOXR:
        log.warning("[tts] 未安装 soxr, 重采样退化为线性插值")
        value = "linear"
    _RESAMPLE_PROVIDER = value
    log.info("[tts] 重采样实现=%s (soxr 可用=%s)", _RESAMPLE_PROVIDER, _HAS_SOXR)


# ─────────────────────────── Base64 ───────────────────────────


def b64_decode(data: Optional[str]) -> bytes:
    """Base64 解码，容错处理换行、``data:...;base64,`` 前缀与非法字符（非法时返回空字节）"""
    if not data:
        return b""
    if isinstance(data, (bytes, bytearray)):
        raw = bytes(data)
    else:
        raw = data.encode("ascii", errors="ignore")
    if isinstance(raw, bytes) and b"base64," in raw[:64]:
        raw = raw.split(b"base64,", 1)[1]
    try:
        return base64.b64decode(raw, validate=False)
    except (binascii.Error, ValueError) as exc:
        log.warning("[tts] Base64 解码失败, 已丢弃该帧: %s", exc)
        return b""


def b64_encode(data: bytes) -> str:
    return base64.b64encode(data).decode("ascii")


# ─────────────────────────── PCM ⇄ float32 ───────────────────────────


def pcm_to_float32(pcm: bytes) -> np.ndarray:
    """PCM16 小端 → float32 [-1, 1]"""
    if not pcm:
        return np.zeros((0,), dtype=np.float32)
    if len(pcm) % SAMPLE_WIDTH:
        pcm = pcm[: len(pcm) - len(pcm) % SAMPLE_WIDTH]
    arr = np.frombuffer(pcm, dtype="<i2")
    return (arr.astype(np.float32) / 32768.0).copy()


def float32_to_pcm(data: np.ndarray) -> bytes:
    """float32 [-1, 1] → PCM16 小端（含削波保护）"""
    if data.size == 0:
        return b""
    clipped = np.clip(data, -1.0, 1.0)
    return (clipped * 32767.0).astype("<i2").tobytes()


def duration_ms(pcm: bytes, sample_rate: int) -> float:
    """一段 PCM 的时长（毫秒）"""
    if not pcm or sample_rate <= 0:
        return 0.0
    return len(pcm) / SAMPLE_WIDTH * 1000.0 / sample_rate


def bytes_for_ms(ms: float, sample_rate: int) -> int:
    """毫秒 → 字节数（对齐到采样点边界，且为偶数字节）"""
    samples = int(round(max(ms, 0.0) * sample_rate / 1000.0))
    return samples * SAMPLE_WIDTH


# ─────────────────────────── 重采样 ───────────────────────────


def resample(pcm: bytes, src_rate: int, dst_rate: int) -> bytes:
    """PCM16 重采样：优先 soxr（多相滤波），未安装或强制 linear 时退化为 numpy 线性插值"""
    if src_rate == dst_rate or not pcm or src_rate <= 0 or dst_rate <= 0:
        return pcm
    if _HAS_SOXR and _RESAMPLE_PROVIDER in ("auto", "soxr"):
        arr = pcm_to_float32(pcm)
        out = soxr.resample(arr, src_rate, dst_rate)
        return float32_to_pcm(out)
    return _resample_linear(pcm, src_rate, dst_rate)


def _resample_linear(pcm: bytes, src_rate: int, dst_rate: int) -> bytes:
    src = pcm_to_float32(pcm)
    if src.size < 2:
        return pcm
    src_len = src.size
    dst_len = max(1, int(round(src_len * dst_rate / src_rate)))
    x = np.linspace(0.0, src_len - 1, num=dst_len, dtype=np.float64)
    x0 = np.floor(x).astype(np.int64)
    x1 = np.minimum(x0 + 1, src_len - 1)
    frac = (x - x0).astype(np.float32)
    out = src[x0] * (1.0 - frac) + src[x1] * frac
    return float32_to_pcm(out)


class StreamResampler:
    """有状态流式重采样器：把上游原生采样率的 PCM 逐块转换到目标采样率，**跨块保持相位连续**。

    TTS 场景上游固定 24kHz、下行需按 Java 请求（电话 8kHz）重采样。若对每个小块独立调用
    一次性 ``resample``，块边界的取整误差会累积成音画漂移；本类优先用 soxr 的流式重采样
    （精确、带内部状态），无 soxr 时退化为「携带上一块末样本」的线性插值，消除块间不连续。
    """

    def __init__(self, src_rate: int, dst_rate: int) -> None:
        self.src_rate = src_rate
        self.dst_rate = dst_rate
        self._noop = (src_rate == dst_rate or src_rate <= 0 or dst_rate <= 0)
        self._soxr_stream = None
        self._last_sample = 0.0  # 线性兜底：上一块最后一个采样点，用于跨块插值
        if not self._noop and _HAS_SOXR and _RESAMPLE_PROVIDER in ("auto", "soxr"):
            try:
                self._soxr_stream = soxr.ResampleStream(src_rate, dst_rate, 1, dtype="float32")
            except Exception as exc:  # noqa: BLE001 - soxr 流式 API 不可用时退化线性
                log.debug("[tts] soxr 流式重采样不可用, 退化线性: %s", exc)
                self._soxr_stream = None

    def push(self, pcm: bytes) -> bytes:
        """送入一块原生采样率 PCM，返回重采样到目标采样率的 PCM（可能为空）"""
        if not pcm:
            return b""
        if self._noop:
            return pcm
        if self._soxr_stream is not None:
            arr = pcm_to_float32(pcm)
            out = self._soxr_stream.resample_chunk(arr)
            return float32_to_pcm(np.asarray(out, dtype=np.float32))
        return self._push_linear(pcm)

    def flush(self) -> bytes:
        """冲刷内部状态，返回残留的重采样 PCM"""
        if self._soxr_stream is not None:
            try:
                out = self._soxr_stream.flush()
                return float32_to_pcm(np.asarray(out, dtype=np.float32))
            except Exception:  # noqa: BLE001
                return b""
        return b""

    def _push_linear(self, pcm: bytes) -> bytes:
        """线性兜底：把「上一块末样本 + 本块全部样本」一起插值，再丢弃首样本对应的输出，保证块间连续"""
        cur = pcm_to_float32(pcm)
        if cur.size == 0:
            return b""
        ratio = self.dst_rate / self.src_rate
        src_len = cur.size
        dst_len = max(1, int(round(src_len * ratio)))
        # 以 self._last_sample 为第 -1 个样本参与插值，消除块边界跳变
        x = (np.arange(dst_len, dtype=np.float64) + 0.5) / ratio - 0.5
        x0 = np.floor(x).astype(np.int64)
        frac = (x - x0).astype(np.float32)
        prev = np.float32(self._last_sample)
        v0 = np.where(x0 >= 0, cur[np.clip(x0, 0, src_len - 1)], prev)
        v1 = cur[np.clip(x0 + 1, 0, src_len - 1)]
        out = v0 * (np.float32(1.0) - frac) + v1 * frac
        self._last_sample = float(cur[-1])
        return float32_to_pcm(out.astype(np.float32))


# ─────────────────────────── WAV 头剥离 ───────────────────────────


def strip_wav_header(data: bytes) -> bytes:
    """若 ``data`` 是 RIFF/WAVE 容器则剥离头部返回裸 PCM，否则原样返回。

    上游 REST 端点即使被要求 ``response_format=pcm``，某些实现仍可能返回带 44 字节头的 WAV；
    Java 框架层会自行封 WAV 头，故这里必须去头，避免双重头部导致播放异常。
    """
    if len(data) < 12 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        return data
    # 遍历 chunk 找到 "data"，返回其载荷（兼容非标准 44 字节头，如含 LIST/fact 扩展块）
    pos = 12
    total = len(data)
    while pos + 8 <= total:
        chunk_id = data[pos:pos + 4]
        (chunk_size,) = struct.unpack("<I", data[pos + 4:pos + 8])
        payload_start = pos + 8
        if chunk_id == b"data":
            payload_end = min(total, payload_start + chunk_size)
            return data[payload_start:payload_end]
        # chunk 按 2 字节对齐
        pos = payload_start + chunk_size + (chunk_size & 1)
    log.warning("[tts] RIFF 容器未找到 data 块, 回退为跳过 44 字节标准头")
    return data[44:]


def wav_wrap(pcm: bytes, sample_rate: int, channels: int = 1) -> bytes:
    """裸 PCM 封装为 WAV（仅调试/落盘用；下发给 Java 的一律是裸 PCM）"""
    if not pcm:
        return b""
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(SAMPLE_WIDTH)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm)
    return buf.getvalue()


# ─────────────────────────── 增益（音量） ───────────────────────────


def apply_gain(pcm: bytes, gain: float) -> bytes:
    """对 PCM 施加线性增益（含削波保护）。gain=1.0 为原音量。"""
    if not pcm or abs(gain - 1.0) < 1e-3 or gain <= 0.0:
        return pcm if gain > 0.0 else b"\x00" * (len(pcm) - len(pcm) % SAMPLE_WIDTH)
    arr = pcm_to_float32(pcm) * np.float32(gain)
    return float32_to_pcm(arr)


def volume_to_gain(volume: Optional[float], unity: float = 50.0) -> float:
    """把 DashScope 音量(0~100，50=标准) 映射为线性增益(0~2)。非法/None → 1.0。"""
    if volume is None:
        return 1.0
    try:
        v = float(volume)
    except (TypeError, ValueError):
        return 1.0
    if v < 0:
        v = 0.0
    gain = v / max(1.0, unity)
    return max(0.0, min(gain, 4.0))


# ─────────────────────────── 切片 ───────────────────────────


def iter_chunks(pcm: bytes, chunk_bytes: int) -> Iterator[bytes]:
    """把整段 PCM 切成不超过 ``chunk_bytes``（偶数对齐）的小片，供逐帧下发 response.audio.delta"""
    if not pcm:
        return
    step = max(SAMPLE_WIDTH, chunk_bytes - (chunk_bytes % SAMPLE_WIDTH))
    for i in range(0, len(pcm), step):
        yield pcm[i:i + step]


# ─────────────────────────── 正弦音生成（mock 后端用） ───────────────────────────


def gen_tone(sample_rate: int, duration_ms: int, freq: float = 440.0,
             amplitude: float = 0.28, fade_ms: int = 12) -> bytes:
    """生成一段带淡入淡出的正弦音 PCM16（mock 后端无模型时产出可听音频，验证播放链路）。

    幅度默认 0.28（约 -11dBFS），避免过大；首尾各 ``fade_ms`` 淡入淡出消除爆音。
    """
    n = max(1, int(sample_rate * max(duration_ms, 1) / 1000))
    t = np.arange(n, dtype=np.float64) / sample_rate
    wave_arr = np.sin(2.0 * math.pi * freq * t).astype(np.float32) * np.float32(amplitude)
    fade = max(1, int(sample_rate * fade_ms / 1000))
    if n >= 2 * fade:
        ramp_in = np.linspace(0.0, 1.0, fade, dtype=np.float32)
        ramp_out = np.linspace(1.0, 0.0, fade, dtype=np.float32)
        wave_arr[:fade] *= ramp_in
        wave_arr[-fade:] *= ramp_out
    return float32_to_pcm(wave_arr)


def chunks_for_text(text: str, min_chunks: int = 2) -> List[int]:
    """按文本长度粗略估算 mock 合成的分片时长序列（ms），让音频长短与文本量正相关。"""
    # 经验值：中文约 220ms/字，至少 480ms，最长 6s；再按 chunk 数量均分
    est_ms = int(max(480, min(6000, len(text or "") * 220)))
    count = max(min_chunks, min(24, est_ms // 200))
    per = max(60, est_ms // count)
    return [per] * count
