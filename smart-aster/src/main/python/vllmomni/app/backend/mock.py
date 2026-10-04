"""Mock 后端：无 GPU 环境验证协议时序与 Java 侧联调。

按真实节奏产出「文本增量 + 24kHz PCM 音频增量」，可模拟：

* 首包延迟（``backend.mock_first_audio_ms``）与生成速度（``backend.mock_realtime_factor``）；
* 指定音频素材（``backend.mock_wav_file``），缺省合成一段柔和提示音；
* Function Calling 全链路（``backend.mock_tool_trigger``：用户转写命中关键字即请求调用首个工具）。

被 ``asyncio.CancelledError`` 取消时立即退出，等价于真实后端的打断语义。
"""

from __future__ import annotations

import asyncio
import logging
import math
import os
import wave
from typing import Any, AsyncIterator, Dict, List

import numpy as np

from .. import audio as audio_util
from ..config import AdapterConfig
from .base import KIND_AUDIO, KIND_FINISH, KIND_TEXT, KIND_TOOL_ARGS, OmniBackend, TurnChunk, TurnRequest

log = logging.getLogger("v3ws.backend.mock")

# 文本增量的分片粒度（字符数）
TEXT_STEP = 4


def _has_tool_result(messages: List[Dict[str, Any]]) -> bool:
    """历史里已有工具执行结果

    真实模型拿到 ``role=tool`` 结果后会基于结果给出最终答复，而不是再调一次同一个工具；
    mock 必须同样表现，否则回传结果后的续答轮次永远出不来音频。
    """
    return any(isinstance(m, dict) and m.get("role") == "tool" for m in messages)


class MockBackend(OmniBackend):
    """本地回环后端"""

    name = "mock"

    def __init__(self, cfg: AdapterConfig) -> None:
        self._cfg = cfg.backend
        self._rate = cfg.model.output_sample_rate
        log.info("[v3ws] mock 后端已启用（仅用于联调，不产生真实语义回复）: rate=%dHz, rtf=%.2f",
                 self._rate, self._cfg.mock_realtime_factor)

    async def stream_turn(self, request: TurnRequest) -> AsyncIterator[TurnChunk]:
        # 1) 工具调用分支：命中触发词则只回工具调用，不回音频（已回传过结果则不再重复调用）
        trigger = self._cfg.mock_tool_trigger
        if trigger and request.tools and not _has_tool_result(request.messages):
            # 当前轮的用户消息体是音频部分，故优先取会话层显式传入的 ASR 转写
            user_text = request.user_transcript or request.last_user_text
            if trigger in user_text:
                tool = request.tools[0].get("function") or {}
                name = str(tool.get("name") or "mock_tool")
                call_id = "call_mock_" + request.request_id[:8]
                arguments = '{"reason":"mock 后端触发工具调用联调"}'
                log.info("[v3ws] mock 触发工具调用: name=%s, callId=%s, 命中转写=%.60s", name, call_id, user_text)
                yield TurnChunk(kind=KIND_TOOL_ARGS, tool_index=0, call_id=call_id, name=name, arguments_delta=arguments)
                yield TurnChunk(kind=KIND_FINISH, finish_reason="tool_calls")
                return

        text = self._cfg.mock_text or "您好，这里是内网 Qwen3-Omni 适配层 mock 回复。"
        # 2) 文本增量（先出文本，贴近真实 Thinker 先行、Talker 跟随的时序）
        for start in range(0, len(text), TEXT_STEP):
            yield TurnChunk(kind=KIND_TEXT, text=text[start : start + TEXT_STEP])
            await asyncio.sleep(0.02)

        if not request.wants_audio:
            yield TurnChunk(kind=KIND_FINISH, finish_reason="stop")
            return

        # 3) 音频增量：首包延迟 + 按实时率节流，保证打断可观测
        await asyncio.sleep(max(0.0, self._cfg.mock_first_audio_ms / 1000.0))
        pcm = self._load_audio()
        chunk_bytes = max(audio_util.SAMPLE_WIDTH, audio_util.bytes_for_ms(100, self._rate))
        chunk_seconds = audio_util.bytes_to_ms(chunk_bytes, self._rate) / 1000.0
        rtf = max(0.01, self._cfg.mock_realtime_factor)
        for chunk in audio_util.iter_chunks(pcm, chunk_bytes):
            yield TurnChunk(kind=KIND_AUDIO, audio=chunk, sample_rate=self._rate)
            await asyncio.sleep(chunk_seconds * rtf)
        yield TurnChunk(kind=KIND_FINISH, finish_reason="stop")

    def _load_audio(self) -> bytes:
        """素材优先取配置的 WAV 文件（自动重采样到输出采样率），否则合成提示音"""
        path = (self._cfg.mock_wav_file or "").strip()
        if path and os.path.isfile(path):
            try:
                return self._read_wav(path)
            except (wave.Error, OSError, ValueError) as exc:
                log.warning("[v3ws] mock 音频素材读取失败, 改用合成音: %s (%s)", path, exc)
        return self._synth_tone(duration_ms=2000, freq=220.0, amplitude=0.18)

    def _read_wav(self, path: str) -> bytes:
        with wave.open(path, "rb") as wf:
            channels = wf.getnchannels()
            width = wf.getsampwidth()
            rate = wf.getframerate()
            frames = wf.readframes(wf.getnframes())
        if width != 2:
            raise ValueError(f"仅支持 16bit WAV, 实际 {width * 8}bit")
        if channels > 1:
            arr = np.frombuffer(frames, dtype="<i2").reshape(-1, channels)
            frames = arr.mean(axis=1).astype("<i2").tobytes()
        return audio_util.resample(frames, rate, self._rate)

    def _synth_tone(self, duration_ms: int, freq: float, amplitude: float) -> bytes:
        """合成带淡入淡出的正弦音（听感上可确认下行链路与采样率正确）"""
        samples = int(self._rate * duration_ms / 1000)
        if samples <= 0:
            return b""
        t = np.arange(samples, dtype=np.float64) / self._rate
        wave_arr = amplitude * np.sin(2.0 * math.pi * freq * t)
        # 20ms 淡入淡出，消除爆音
        fade = max(1, int(self._rate * 0.02))
        ramp_in = np.linspace(0.0, 1.0, min(fade, samples))
        ramp_out = np.linspace(1.0, 0.0, min(fade, samples))
        wave_arr[: ramp_in.size] *= ramp_in
        wave_arr[-ramp_out.size :] *= ramp_out
        return audio_util.float32_to_pcm(wave_arr.astype(np.float32))

    async def transcribe(self, pcm: bytes, sample_rate: int, language: str = "zh") -> str:
        ms = audio_util.duration_ms(pcm, sample_rate)
        return f"（mock 转写：用户语音时长 {ms:.0f} 毫秒）" if pcm else ""

    async def health(self) -> bool:
        return True

    async def close(self) -> None:
        return None
