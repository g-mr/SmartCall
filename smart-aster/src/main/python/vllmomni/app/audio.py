"""音频工具：Base64、PCM16 与 numpy 互转、重采样、WAV 封装、分片。

全链路采样率约定（与 ``BailianRealtimeOmniV3Adapter`` 一致）：

* 上行：Java 侧把 8kHz 电话音频 2 倍升采样为 **16kHz / 16bit / 单声道** PCM 后 Base64 上送；
* 下行：适配层必须回 **24kHz / 16bit / 单声道** PCM，Java 侧播放器负责降到 8kHz。
"""

from __future__ import annotations

import base64
import binascii
import io
import logging
import wave
from typing import Iterator, Optional, Tuple

import numpy as np

log = logging.getLogger("v3ws.audio")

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
    """设定进程级重采样实现（服务启动时按 ``output.resample_provider`` 调用一次）"""
    global _RESAMPLE_PROVIDER
    value = (provider or "auto").strip().lower()
    if value not in ("auto", "soxr", "linear"):
        log.warning("[v3ws] 未知重采样实现 %s, 已回退为 auto", provider)
        value = "auto"
    if value == "soxr" and not _HAS_SOXR:
        log.warning("[v3ws] 未安装 soxr, 重采样退化为线性插值")
        value = "linear"
    _RESAMPLE_PROVIDER = value
    log.info("[v3ws] 重采样实现=%s (soxr 可用=%s)", _RESAMPLE_PROVIDER, _HAS_SOXR)


def b64_decode(data: Optional[str]) -> bytes:
    """Base64 解码，容错处理换行与非法字符（非法时返回空字节而非抛错断连）"""
    if not data:
        return b""
    if isinstance(data, (bytes, bytearray)):
        raw = bytes(data)
    else:
        raw = data.encode("ascii", errors="ignore")
    try:
        return base64.b64decode(raw, validate=False)
    except (binascii.Error, ValueError) as exc:
        log.warning("[v3ws] Base64 解码失败, 已丢弃该帧: %s", exc)
        return b""


def b64_encode(data: bytes) -> str:
    return base64.b64encode(data).decode("ascii")


def pcm_to_float32(pcm: bytes) -> np.ndarray:
    """PCM16 小端 → float32 [-1, 1]"""
    if not pcm:
        return np.zeros((0,), dtype=np.float32)
    # 奇数长度截断，避免 frombuffer 报错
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
    """一段 PCM 的播放时长（毫秒）"""
    if not pcm or sample_rate <= 0:
        return 0.0
    return len(pcm) / SAMPLE_WIDTH * 1000.0 / sample_rate


def bytes_to_ms(byte_count: int, sample_rate: int) -> float:
    """字节数 → 毫秒（下行节流按已投递量推算播放时长，避免构造临时字节串）"""
    if byte_count <= 0 or sample_rate <= 0:
        return 0.0
    return byte_count / SAMPLE_WIDTH * 1000.0 / sample_rate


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
    if src_rate == dst_rate or not pcm:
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
    # 目标索引映射回源坐标，末端钳位到最后一个采样点
    x = np.linspace(0.0, src_len - 1, num=dst_len, dtype=np.float64)
    x0 = np.floor(x).astype(np.int64)
    x1 = np.minimum(x0 + 1, src_len - 1)
    frac = (x - x0).astype(np.float32)
    out = src[x0] * (1.0 - frac) + src[x1] * frac
    return float32_to_pcm(out)


def wav_wrap(pcm: bytes, sample_rate: int, channels: int = 1) -> bytes:
    """裸 PCM 封装为 WAV（ASR 引擎与部分推理后端只接受带头音频）"""
    if not pcm:
        return b""
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(SAMPLE_WIDTH)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm)
    return buf.getvalue()


def wav_unwrap(payload: bytes) -> Tuple[bytes, Optional[int]]:
    """从 WAV 容器提取裸 PCM，返回 ``(pcm, sample_rate)``；非 WAV 原样返回 ``(payload, None)``

    vLLM-Omni 的 ``message.audio.data`` 解码后是完整 WAV 文件，而协议下发给 Java 侧的
    ``response.audio.delta`` 必须是裸 PCM——RIFF 头若被当音频播放，会先炸出一声爆音。
    流式分片下只有首片带头，后续分片不是 RIFF 而直接原样返回，因此本函数对分片流天然安全；
    块长字段在流式写入时常为 0 或 0xFFFFFFFF，故按 RIFF 块手工游走而不用 ``wave`` 模块。
    """
    if len(payload) < 12 or payload[:4] != b"RIFF" or payload[8:12] != b"WAVE":
        return payload, None
    sample_rate: Optional[int] = None
    channels = 1
    width = SAMPLE_WIDTH
    pcm = b""
    pos = 12
    while pos + 8 <= len(payload):
        chunk_id = payload[pos : pos + 4]
        size = int.from_bytes(payload[pos + 4 : pos + 8], "little")
        body = pos + 8
        if chunk_id == b"fmt ":
            if body + 8 <= len(payload):
                channels = max(1, int.from_bytes(payload[body + 2 : body + 4], "little"))
                sample_rate = int.from_bytes(payload[body + 4 : body + 8], "little") or None
            if body + 16 <= len(payload):
                bits = int.from_bytes(payload[body + 14 : body + 16], "little")
                if bits in (8, 16, 24, 32):
                    width = bits // 8
        elif chunk_id == b"data":
            remaining = max(0, len(payload) - body)
            declared = size if 0 < size <= remaining else remaining
            pcm = payload[body : body + declared]
            break
        pos = body + size + (size & 1)  # RIFF 块按 2 字节对齐
    if not pcm:
        return b"", sample_rate
    if width != SAMPLE_WIDTH:
        pcm = _to_pcm16(pcm, width)
    if channels > 1:
        pcm = _downmix_mono(pcm, channels)
    return pcm, sample_rate


def _to_pcm16(pcm: bytes, width: int) -> bytes:
    """非 16bit 位宽归一到 16bit（后端偶发返回 float32 / 24bit / 8bit 无符号 WAV）"""
    if width == SAMPLE_WIDTH:
        return pcm
    if width == 4:
        return float32_to_pcm(np.frombuffer(pcm[: len(pcm) - len(pcm) % 4], dtype="<f4"))
    if width == 1:
        data = np.frombuffer(pcm, dtype=np.uint8).astype(np.int16)
        return ((data - 128) * 256).astype("<i2").tobytes()
    if width == 3:
        usable = pcm[: len(pcm) - len(pcm) % 3]
        raw = np.frombuffer(usable, dtype=np.uint8).astype(np.int32).reshape(-1, 3)
        values = raw[:, 0] | (raw[:, 1] << 8) | (raw[:, 2] << 16)
        values = np.where(values & 0x800000, values - (1 << 24), values)
        return (values >> 8).astype("<i2").tobytes()
    return pcm


def _downmix_mono(pcm: bytes, channels: int) -> bytes:
    """多声道 16bit PCM 取均值降为单声道（协议约定下行为 mono）"""
    if channels <= 1:
        return pcm
    stride = SAMPLE_WIDTH * channels
    data = np.frombuffer(pcm[: len(pcm) - len(pcm) % stride], dtype="<i2")
    return data.reshape(-1, channels).mean(axis=1).astype("<i2").tobytes()


def data_url(pcm: bytes, sample_rate: int, container: str = "wav") -> str:
    """构造 ``data:audio/wav;base64,...`` 形式的音频入参（audio_url 风格后端使用）"""
    payload = wav_wrap(pcm, sample_rate) if container == "wav" else pcm
    mime = "audio/wav" if container == "wav" else f"audio/L{SAMPLE_WIDTH * 8};rate={sample_rate}"
    return f"data:{mime};base64,{b64_encode(payload)}"


def iter_chunks(pcm: bytes, chunk_bytes: int) -> Iterator[bytes]:
    """按固定字节数切片（末片可短），chunk_bytes 必须为正偶数"""
    if chunk_bytes <= 0:
        chunk_bytes = 1
    step = chunk_bytes - (chunk_bytes % SAMPLE_WIDTH)
    for offset in range(0, len(pcm), step):
        yield pcm[offset : offset + step]
