"""电话回声消除（WebRTC APM，纯 CPU、原生 C++ 实现，占用极低）。

服务端 agent 处在数字侧，没有麦克风/扬声器耦合，回声来自 AI 的 TTS 音频经
SIP/电话线路衰减、延迟后反射回来，被 ASR 当成“用户在说话”，引发误打断，也会把
AI 自己的话识别进对话历史。

WebRTC 的 AudioProcessingModule（APM）用自适应滤波做“减法”消回声，需要两路：
  * 参考路（远端 render）= AI 播出去的 TTS 音频 -> process_reverse_stream（只分析）
  * 采集路（近端 capture）= 对端回传的音频       -> process_stream（就地减掉回声）
两路都必须是 10ms、同采样率、单声道帧。这里统一在 16kHz 单声道处理（ASR 本就要
16k，省一次重采样）。所有滤波在 APM 内部的 C++ 里完成，CPU 占用很低。

一通电话一个实例：APM 内部是随通话自适应的滤波状态，不能跨通话复用，因此随
Agent 实例创建、随通话结束销毁（换 FreeSWITCH 之外的网关也照样生效）。
"""

from __future__ import annotations

from collections import deque
from collections.abc import Callable

from livekit import rtc
from livekit.agents.utils.audio import AudioByteStream
from livekit.agents.voice.io import AudioInput

from ..logging_utils import logger

# AEC 统一工作采样率/声道；10ms = 160 采样
_AEC_RATE = 16000
_AEC_CHANNELS = 1
_SAMPLES_10MS = _AEC_RATE // 100


class EchoCanceller:
    """把 TTS 参考音与对端采集音喂给 APM，输出消完回声的 16k/10ms 帧。"""

    def __init__(
        self,
        *,
        stream_delay_ms: int = 100,
        noise_suppression: bool = True,
        high_pass_filter: bool = True,
    ) -> None:
        self._apm = rtc.AudioProcessingModule(
            echo_cancellation=True,
            noise_suppression=noise_suppression,
            high_pass_filter=high_pass_filter,
            # 自动增益会放大底噪、干扰 ASR，音量交给 TTS/ASR 自己控，这里固定关闭
            auto_gain_control=False,
        )
        try:
            self._apm.set_stream_delay_ms(int(stream_delay_ms))
        except Exception as exc:  # noqa: BLE001 设失败用默认值即可
            logger.warning("【AEC】设置回声路径延迟失败，用默认值：%s", exc)
        # 帧长不定，先攒够 10ms 再喂 APM（参考路/采集路各一条缓冲）
        self._render_buf = AudioByteStream(
            _AEC_RATE, _AEC_CHANNELS, samples_per_channel=_SAMPLES_10MS
        )
        self._capture_buf = AudioByteStream(
            _AEC_RATE, _AEC_CHANNELS, samples_per_channel=_SAMPLES_10MS
        )
        self._render_frames: deque[rtc.AudioFrame] = deque()
        self._render_paused = False
        self._silence = bytes(_SAMPLES_10MS * 2)
        # 输入采样率 != 16k 时才懒建重采样器（按输入采样率缓存复用）
        self._render_rs: rtc.AudioResampler | None = None
        self._capture_rs: rtc.AudioResampler | None = None
        self._render_rate = 0
        self._capture_rate = 0

    def _to_16k(self, frame: rtc.AudioFrame, *, render: bool) -> list[rtc.AudioFrame]:
        """把单声道帧重采样到 16k；已是 16k 或非单声道则原样放行。"""
        if frame.num_channels != _AEC_CHANNELS or frame.sample_rate == _AEC_RATE:
            return [frame]
        if render:
            if self._render_rs is None or self._render_rate != frame.sample_rate:
                self._render_rs = rtc.AudioResampler(
                    frame.sample_rate, _AEC_RATE, num_channels=_AEC_CHANNELS
                )
                self._render_rate = frame.sample_rate
            return self._render_rs.push(frame)
        if self._capture_rs is None or self._capture_rate != frame.sample_rate:
            self._capture_rs = rtc.AudioResampler(
                frame.sample_rate, _AEC_RATE, num_channels=_AEC_CHANNELS
            )
            self._capture_rate = frame.sample_rate
        return self._capture_rs.push(frame)

    def push_render(self, frame: rtc.AudioFrame) -> None:
        """排队待播放的参考帧；由采集路按真实的 10ms 音频时钟消费。"""
        if self._render_paused:
            return
        try:
            for f in self._to_16k(frame, render=True):
                for chunk in self._render_buf.write(f.data.tobytes()):
                    self._render_frames.append(chunk)
        except Exception as exc:  # noqa: BLE001 参考路异常不能影响 TTS 播报
            logger.warning("【AEC】参考路处理异常（跳过本帧）：%s", exc)

    def pause_render(self) -> None:
        self._render_paused = True

    def resume_render(self) -> None:
        self._render_paused = False

    def clear_render(self) -> None:
        self._render_frames.clear()
        self._render_buf.clear()

    def process_capture(
        self, frame: rtc.AudioFrame, capture_tap: Callable[[bytes | None], None] | None = None,
    ) -> list[rtc.AudioFrame]:
        """处理采集路：就地减掉回声，返回消完回声的 16k/10ms 帧供 ASR 使用。

        输入不足 10ms 时先缓冲、返回空列表；攒够后一次吐出多帧。出错时退回原始
        帧，避免 ASR 断流。
        """
        out: list[rtc.AudioFrame] = []
        raw: list[bytes] = []
        try:
            for f in self._to_16k(frame, render=False):
                for chunk in self._capture_buf.write(f.data.tobytes()):
                    # TTS can synthesize several seconds in one burst. Feeding that
                    # burst directly into APM advances its render clock far ahead
                    # of the microphone echo. Advance both clocks once per frame,
                    # including silence while the agent is idle or paused.
                    reference = (self._render_frames.popleft()
                                 if self._render_frames and not self._render_paused
                                 else rtc.AudioFrame(
                                     self._silence, _AEC_RATE, _AEC_CHANNELS, _SAMPLES_10MS,
                                 ))
                    self._apm.process_reverse_stream(reference)
                    if capture_tap is not None:
                        raw.append(chunk.data.tobytes())
                    self._apm.process_stream(chunk)  # 就地消回声
                    out.append(chunk)
        except Exception as exc:  # noqa: BLE001 出错退回原始音频，别让 ASR 断流
            logger.warning("【AEC】采集路处理异常，退回原始音频：%s", exc)
            if capture_tap is not None:
                capture_tap(None)
            return [frame]
        if capture_tap is not None:
            for pcm in raw:
                capture_tap(pcm)
        return out


class EchoCancelledInput(AudioInput):
    """Clean capture once before the SDK fans it out to VAD and STT."""

    def __init__(
        self, source: AudioInput, canceller: EchoCanceller,
        capture_tap: Callable[[bytes | None], None] | None = None,
    ) -> None:
        super().__init__(label="echo-cancelled telephone input", source=source)
        self._canceller = canceller
        self._capture_tap = capture_tap
        self._frames: deque[rtc.AudioFrame] = deque()

    async def __anext__(self) -> rtc.AudioFrame:
        while not self._frames:
            frame = await self.source.__anext__()
            self._frames.extend(self._canceller.process_capture(frame, self._capture_tap))
        return self._frames.popleft()
