"""入站媒体链路统计：把媒体往返延迟归因到「抖动缓冲」还是「网络」。

录音对齐只能测出媒体往返 D+U 的**总量**（见 ``logs/latency-analysis/media_probe.py``）；
要把上行 U 与下行 D 分开，得让 Asterisk 与 agent 两端时钟严格同步，代价大且不稳固。
但入站 RTP 统计直接给出音频在 agent 侧抖动缓冲里停留的平均时长与自适应目标值——
**这部分是配置可调的**，扣掉它，剩下的才是真正的网络与拓扑开销。缺了这一段，
D+U 只能整体记在「网络」头上，改了拓扑也不知道改对没有。

只采入站：下行音频的缓冲发生在 livekit-sip 与 Asterisk 内部，agent 侧统计看不到，
故下行只能靠录音对齐的总量减去上行来推断。

这些字段全是**累计量**，必须取两次采样的差值再相除；直接读瞬时值会被通话开头的
冷启动摊平，看起来一切正常。
"""

from __future__ import annotations

import asyncio
import time
from dataclasses import dataclass

from livekit import rtc

from ..logging_utils import logger

#: 采样间隔。一通电话每轮约 5~15s，5s 一采既能看清单轮内的波动又不至于刷屏。
_SAMPLE_INTERVAL_S = 5.0

#: ``RtcStats`` 把各类统计放在同名 oneof 里，一个条目只承载一种统计。
_STATS_ONEOF = "stats"


@dataclass(frozen=True)
class _Counters:
    """一次采样的原始累计值。``at`` 用本地单调钟，区间长度不依赖对端时间戳。"""

    at: float
    jb_delay: float        # 累计：每个样本在抖动缓冲里停留的秒数之和
    jb_target: float       # 累计：自适应缓冲的目标停留时长
    jb_min: float          # 累计：自适应缓冲的最小停留时长
    jb_emitted: int        # 累计：出缓冲的样本数（上面三项的分母）
    processing: float      # 累计：解码等处理时延
    jitter: float          # 瞬时：网络抖动（秒）
    lost: int              # 累计丢包
    received: int          # 累计收包
    concealed: int         # 累计丢包补偿样本数
    samples_received: int  # 累计收到的样本数（补偿率的分母）
    play_delay: float      # 累计：播放时延
    play_samples: int      # 累计：播放样本数


def _avg_ms(total_s: float, count: int) -> float | None:
    """累计秒数 ÷ 累计样本数 = 平均每样本停留秒数，×1000 得毫秒。

    两个量都是「每样本」口径，相除即得平均时长，**不需要知道采样率**——
    电话是 8k、WebRTC 内部按 48k 统计，用采样率换算反而会算错。
    """
    return total_s / count * 1000 if count > 0 else None


def _fmt(value: float | None) -> str:
    return "-" if value is None else f"{value:.0f}ms"


async def _collect(track: rtc.Track) -> _Counters | None:
    """读一次轨道统计；拿不到入站 RTP 条目就返回 None（音轨尚未真正开始收流）。"""
    inbound = None
    playout = None
    for entry in await track.get_stats():
        which = entry.WhichOneof(_STATS_ONEOF)
        if which == "inbound_rtp":
            inbound = entry.inbound_rtp
        elif which == "media_playout":
            playout = entry.media_playout
    if inbound is None:
        return None
    rich = inbound.inbound
    recv = inbound.received
    audio = playout.audio_playout if playout is not None else None
    return _Counters(
        at=time.monotonic(),
        jb_delay=rich.jitter_buffer_delay,
        jb_target=rich.jitter_buffer_target_delay,
        jb_min=rich.jitter_buffer_minimum_delay,
        jb_emitted=rich.jitter_buffer_emitted_count,
        processing=rich.total_processing_delay,
        jitter=recv.jitter,
        lost=recv.packets_lost,
        received=recv.packets_received,
        concealed=rich.concealed_samples,
        samples_received=rich.total_samples_received,
        play_delay=audio.total_playout_delay if audio is not None else 0.0,
        play_samples=audio.total_samples_count if audio is not None else 0,
    )


def _report(prev: _Counters, cur: _Counters) -> None:
    emitted = cur.jb_emitted - prev.jb_emitted
    got = cur.samples_received - prev.samples_received
    played = cur.play_samples - prev.play_samples
    if emitted < 0 or got < 0 or played < 0:
        # 计数器回退＝重协商或重连后统计重置，本次差值无意义；下一轮重新取基线。
        logger.info("【链路】统计计数器重置，重新取基线")
        return
    if emitted == 0 and played == 0:
        return  # 区间内没有音频流动（静默或未接通），打出来全是 0 只会误导
    conceal = (cur.concealed - prev.concealed) / got * 100 if got > 0 else 0.0
    logger.info(
        "【链路】入站 抖动缓冲=%s 目标=%s 最小=%s 处理=%s 播放=%s "
        "网络抖动=%.0fms 丢包=+%d 补偿=%.1f%% 区间=%.1fs",
        _fmt(_avg_ms(cur.jb_delay - prev.jb_delay, emitted)),
        _fmt(_avg_ms(cur.jb_target - prev.jb_target, emitted)),
        _fmt(_avg_ms(cur.jb_min - prev.jb_min, emitted)),
        _fmt(_avg_ms(cur.processing - prev.processing, emitted)),
        _fmt(_avg_ms(cur.play_delay - prev.play_delay, played)),
        cur.jitter * 1000,
        cur.lost - prev.lost,
        conceal,
        cur.at - prev.at,
    )


async def sample_link_stats(track: rtc.Track, *, interval: float = _SAMPLE_INTERVAL_S) -> None:
    """周期采样入站音轨统计并按 INFO 打点，直到任务被取消。

    这是**诊断旁路**：采样异常只降级为 debug 一行，绝不向调用方抛出，
    读不到统计最多是没日志，音频链路照常。
    """
    prev: _Counters | None = None
    while True:
        await asyncio.sleep(interval)
        try:
            cur = await _collect(track)
            if cur is not None:
                if prev is not None:
                    _report(prev, cur)
                prev = cur
        except asyncio.CancelledError:
            raise
        except Exception as exc:  # noqa: BLE001 诊断不得拖垮通话
            logger.debug("【链路】采样失败：%s", exc)
