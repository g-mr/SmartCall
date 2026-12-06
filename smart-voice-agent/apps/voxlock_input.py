"""VoxLock 目标说话人提取输入包装器（旁人防护消融实验）。

把 AudioSocket 8k 输入升采样到 16k，经 VoxLock（REAL-TSE causal BSRNN，int8 ONNX）
流式提取注册主叫、屏蔽旁人/AI 回声，输出 16k 帧供 AEC/VAD/STT 消费。

注册：AI 空闲（playing 为假）时采集主叫语音，攒够 3s 启动 VoxLock stream；
注册前直通（不丢音频），注册后提取。VoxLock 不可用时整体直通兜底，不断流。
模型无关：本包装器只做音频层提取，与下游对话模型/断句方式无关。
"""

from __future__ import annotations

import asyncio
from collections import deque
from collections.abc import Callable
from functools import lru_cache
from pathlib import Path

import numpy as np
from livekit import rtc
from livekit.agents.voice.io import AudioInput

from .logging_utils import logger

_PHONE_RATE = 8000
_VL_RATE = 16000
_FRAME_SAMPLES = 320          # 20ms @16k 输出帧
_ENROLL_SAMPLES = 3 * _VL_RATE  # VoxLock 需 ≥3s 主叫样本
_ENROLL_RMS = 0.008           # 注册能量门限：只采集语音帧，避免静音污染注册样本（高于数字静音，低于正常语音）
_MODEL_DIR = Path(__file__).resolve().parent.parent / "models" / "voxlock"


@lru_cache(maxsize=1)
def load_voxlock(precision: str = "int8"):
    """进程级共享 VoxLock 实例（ONNX 会话线程安全，每通 stream 状态独立）；prewarm 预加载避免阻塞事件循环。"""
    import voxlock
    return voxlock.VoxLock(model_dir=str(_MODEL_DIR), precision=precision, threads=2)


class VoxLockInput(AudioInput):
    """Wrap an 8k telephone input, extract the enrolled caller at 16k via VoxLock."""

    def __init__(self, source: AudioInput, playing: Callable[[], bool],
                 *, precision: str = "int8") -> None:
        super().__init__(label="voxlock telephone input", source=source)
        self._source = source
        self._playing = playing
        self._rs = rtc.AudioResampler(_PHONE_RATE, _VL_RATE, num_channels=1)
        self._out: deque[float] = deque()
        self._enroll: list[np.ndarray] = []
        self._enroll_n = 0
        self._stream = None
        self._enabled = True
        try:
            self._vl = load_voxlock(precision)
        except Exception as exc:  # noqa: BLE001 模型缺失/依赖失败 → 直通兜底
            logger.error("【VoxLock】初始化失败，本通直通（旁人防护降级）：%s", exc)
            self._enabled = False

    def _start_stream(self) -> None:
        sample = np.concatenate(self._enroll)[:_ENROLL_SAMPLES]
        self._stream = self._vl.stream(sample)
        self._enroll = []
        logger.info("【VoxLock】主叫注册完成 %.2fs，开始目标说话人提取", len(sample) / _VL_RATE)

    async def __anext__(self) -> rtc.AudioFrame:
        while len(self._out) < _FRAME_SAMPLES:
            frame = await self._source.__anext__()
            for f16 in self._rs.push(frame):
                samples = np.frombuffer(f16.data.tobytes(), dtype=np.int16).astype(np.float32) / 32768.0
                if not self._enabled:
                    self._out.extend(samples)
                    continue
                if self._stream is None:
                    # 注册前直通；仅采集 AI 空闲且有声（能量门限）的主叫语音作注册样本，避免静音污染
                    self._out.extend(samples)
                    if not self._playing() and float(np.sqrt(np.mean(samples ** 2))) > _ENROLL_RMS:
                        self._enroll.append(samples)
                        self._enroll_n += len(samples)
                        if self._enroll_n >= _ENROLL_SAMPLES:
                            try:
                                # 注册含 enroll ONNX 推理，offload 线程避免阻塞事件循环
                                await asyncio.to_thread(self._start_stream)
                            except Exception as exc:  # noqa: BLE001
                                logger.error("【VoxLock】注册失败，降级直通：%s", exc)
                                self._enabled = False
                else:
                    try:
                        # 提取推理 offload 线程：同步 ONNX 会阻塞事件循环致输出 pacing 抖动（电流声/长停顿）
                        self._out.extend(await asyncio.to_thread(self._stream.push, samples))
                    except Exception as exc:  # noqa: BLE001 提取异常退回直通，别断流
                        logger.warning("【VoxLock】提取异常，本帧直通：%s", exc)
                        self._out.extend(samples)
        chunk = np.fromiter((self._out.popleft() for _ in range(_FRAME_SAMPLES)),
                            dtype=np.float32, count=_FRAME_SAMPLES)
        pcm = np.clip(chunk * 32768.0, -32768, 32767).astype(np.int16).tobytes()
        return rtc.AudioFrame(pcm, _VL_RATE, 1, _FRAME_SAMPLES)