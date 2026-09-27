"""音频工具：Base64、PCM16 与 numpy 互转、重采样、WAV 封装。

采样率约定（与 ``DashScopeProperty.AsrOption`` 一致）：

* 上行：Java 侧把话机音频（默认 8kHz / 16bit / 单声道 PCM）原样 Base64 上送，
  ``input_audio_buffer.append`` 的 ``audio`` 字段即裸 PCM16；
* 转写：Qwen3-ASR 内部按 16kHz 提取特征，故送模型前统一重采样到
  ``model.transcribe_sample_rate``（默认 16000）再封装为 WAV。
"""

from __future__ import annotations

import base64
import binascii
import io
import logging
import wave
from typing import Optional

import numpy as np

log = logging.getLogger("asr.audio")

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
        log.warning("[asr] 未知重采样实现 %s, 已回退为 auto", provider)
        value = "auto"
    if value == "soxr" and not _HAS_SOXR:
        log.warning("[asr] 未安装 soxr, 重采样退化为线性插值")
        value = "linear"
    _RESAMPLE_PROVIDER = value
    log.info("[asr] 重采样实现=%s (soxr 可用=%s)", _RESAMPLE_PROVIDER, _HAS_SOXR)


def b64_decode(data: Optional[str]) -> bytes:
    """Base64 解码，容错处理换行与非法字符（非法时返回空字节而非抛错断连）"""
    if not data:
        return b""
    if isinstance(data, (bytes, bytearray)):
        raw = bytes(data)
    else:
        raw = data.encode("ascii", errors="ignore")
    # 部分 SDK 会带 "data:audio/wav;base64," 前缀，剥离后再解码
    if isinstance(raw, bytes) and b"base64," in raw[:64]:
        raw = raw.split(b"base64,", 1)[1]
    try:
        return base64.b64decode(raw, validate=False)
    except (binascii.Error, ValueError) as exc:
        log.warning("[asr] Base64 解码失败, 已丢弃该帧: %s", exc)
        return b""


def b64_encode(data: bytes) -> str:
    return base64.b64encode(data).decode("ascii")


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
    """毫秒 → 字节数（对齐到采样点边界）"""
    samples = int(round(max(ms, 0.0) * sample_rate / 1000.0))
    return samples * SAMPLE_WIDTH


def rms(pcm: bytes) -> float:
    """16bit 幅值域的 RMS（能量 VAD 用）"""
    arr = pcm_to_float32(pcm)
    if arr.size == 0:
        return 0.0
    return float(np.sqrt(np.mean(np.square(arr, dtype=np.float64))) * 32768.0)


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


def wav_wrap(pcm: bytes, sample_rate: int, channels: int = 1) -> bytes:
    """裸 PCM 封装为 WAV（Qwen3-ASR 的 audio_url 入参需要带头音频）"""
    if not pcm:
        return b""
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(SAMPLE_WIDTH)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm)
    return buf.getvalue()


def data_url(pcm: bytes, sample_rate: int, container: str = "wav") -> str:
    """构造 ``data:audio/wav;base64,...`` 形式的音频入参（audio_url 风格后端使用）"""
    payload = wav_wrap(pcm, sample_rate) if container == "wav" else pcm
    mime = "audio/wav" if container == "wav" else f"audio/L{SAMPLE_WIDTH * 8};rate={sample_rate}"
    return f"data:{mime};base64,{b64_encode(payload)}"
