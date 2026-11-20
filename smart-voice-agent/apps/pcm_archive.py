"""轮次 PCM 归档上行（§6.4）：把 user／bot 两个方向的音频按段流式上报 Java 留档。

**为什么需要**：customize 架构下音频不经 JVM（§6.1 L365），Java 的轮次留档拿不到
PCM；整通 MixMonitor 是通话录音主档（§6.4 L419），但轮次级留档（哪句话对应哪段
音频）只能由产生音频的 Python 侧上报。

协议（§6.4 L409-412）：每段先发 JSON 描述符 ``audio.start``（streamId／方向／关联
ID／turnSeq／采样率／段序号），随后二进制 PCM 帧（16 字节大端头，单帧 ≤16KiB），段尾
``audio.end`` 声明块数／字节数／sha256 供 Java 对账。

**诚实上报，绝不伪造**：
  * 段尾对账前必须 :meth:`JavaChannel.flush` 排空队列——控制帧优先级高于媒体，不排空
    则 ``audio.end`` 会超越尚未写出的 PCM 抵达 Java，对账必然失败；
  * 超单段上限（§6.4 L413）即停止补存，但**摘要与字节数继续按完整段记账**，使 Java
    对账失败从而如实标记缺口，而不是伪报一个"完整"的截断段；
  * holder≠owner（跨节点）时 PCM 帧被 Java 侧直接丢弃（音频不经中继，§5.2 L335），
    描述符仍到达，同样由对账失败如实标记缺口——本模块无需感知拓扑；
  * **重连补块**（§6.4 L411）：每段保留已发块的有界尾部缓存，重连后按 owner 经
    ``session.resync`` 回告的收包水位补发缺块；补不回的（缓存已淘汰／跨节点）仍由
    ``audio.end`` 对账失败标缺口——补块只是 best-effort 留档，整通主档始终是 MixMonitor。
"""

from __future__ import annotations

import hashlib
import itertools
from collections import deque
from typing import Any

from livekit import rtc

from .control_protocol import MAX_PCM_BYTES
from .java_channel import chunk_pcm
from .logging_utils import logger

# §6.4 L413 单段缓冲上限：user 20s、bot 60s（s16le 单声道，按各自采样率折算字节）
USER_SEGMENT_MAX_BYTES = 20 * 8000 * 2
BOT_SEGMENT_MAX_BYTES = 60 * 24000 * 2

#: VAD 判定滞后补偿：``START_OF_SPEECH`` 到达时用户其实已说了 ``prefix_padding_ms``，
#: 用预卷环补回句首，否则留档开头被吃掉一截。32 帧 ×50ms ≈ 1.6s（@16k 约 51KiB）。
PREROLL_FRAMES = 32

#: 重连补块的已发块缓存上限（§6.4 L411）：单帧 ≤16KiB，96 块 ≈ 1.5MiB/段，
#: 足以覆盖 30s 重连窗口内 bot 方向（24kHz）的全部音频量。
#: ponytail: 只缓存尾部有限块而非整段——整段缓存在 bot 上限下需 180 块/2.88MiB，
#:   会把 Python 常驻内存翻倍（与 Java 侧 8MiB 会话归档预算叠加）；超出窗口而被淘汰的
#:   丢失由 ``audio.end`` 对账失败如实标缺口（§6.4 L414）。若线上重连窗口拉长再上调。
RESEND_CACHE_CHUNKS = 96


class PcmSegment:
    """一个音频段：流式切块上行，收尾声明块数／字节数／摘要供 Java 对账。

    采样率归一：段按声明的目标采样率记账，输入帧采样率不同则用
    :class:`rtc.AudioResampler` 转换（WebRTC APM 恒输出 16k，而电话侧契约是 8k，
    见 :mod:`apps.common.echo_cancel`）；重采样器是流式有状态的，故**每段独占一个**，
    收尾时 ``flush()`` 吐出尾部残留，避免段尾丢几十毫秒。
    """

    def __init__(
        self,
        *,
        channel: Any,
        stream_id: int,
        direction: str,
        sample_rate: int,
        turn_seq: int,
        segment_seq: int,
        utterance_id: str | None,
        response_id: str | None,
        max_bytes: int,
    ) -> None:
        self._ch = channel
        self.stream_id = stream_id
        self.direction = direction
        self.sample_rate = sample_rate
        self._turn_seq = turn_seq
        self._segment_seq = segment_seq
        self._utterance_id = utterance_id
        self._response_id = response_id
        self._max_bytes = max_bytes
        self._buf = bytearray()
        self._digest = hashlib.sha256()
        self._chunks = 0
        self._bytes = 0
        self._rs: rtc.AudioResampler | None = None
        self._rs_rate = 0
        self._truncated = False
        self._finished = False
        # §6.4 L411 重连补块：已发块的有界尾部缓存（``chunkSeq`` 段内单调），收尾即清空——
        # ``audio.end`` 已声明后 Java 会移除该段，补来的帧只会被当孤儿丢弃。
        self._sent: deque[tuple[int, bytes]] = deque(maxlen=RESEND_CACHE_CHUNKS)

    @property
    def byte_count(self) -> int:
        """本段完整字节数（含超限后停止补存的部分，与摘要口径一致）。"""
        return self._bytes

    async def start(self) -> None:
        """发段描述符（必须先于本段任何 PCM 帧到达 Java）。"""
        await self._ch.send(
            "audio.start",
            streamId=self.stream_id,
            direction=self.direction,
            utteranceId=self._utterance_id,
            responseId=self._response_id,
            turnSeq=self._turn_seq,
            format={"sampleRate": self.sample_rate, "channels": 1, "encoding": "s16le"},
            segmentSeq=self._segment_seq,
        )

    async def write(self, frame: rtc.AudioFrame) -> None:
        """喂一帧音频（原帧由调用方继续下发给 STT／RoomIO，本段只旁路留档）。"""
        if self._finished:
            return
        await self._accumulate(self._resample(frame))

    async def finish(self) -> None:
        """收尾（幂等）：吐重采样尾帧 → 发剩余块 → 排空队列 → 声明对账信息。"""
        if self._finished:
            return
        self._finished = True
        if self._rs is not None:
            tail = bytearray()
            for frame in self._rs.flush():
                tail += bytes(frame.data)
            if tail:
                await self._accumulate(bytes(tail))
        for chunk in chunk_pcm(bytes(self._buf)):
            await self._emit(chunk)
        self._buf.clear()
        # 控制帧会超越未写出的 PCM（§6.3 L405），必须先排空再声明对账，否则 Java 实收
        # 块数必然少于声明值，把一段完整音频误判为缺口。
        flushed = await self._ch.flush()
        await self._ch.send(
            "audio.end",
            streamId=self.stream_id,
            chunks=self._chunks,
            bytes=self._bytes,
            sha256=self._digest.hexdigest(),
        )
        if not flushed or self._truncated:
            # 不伪造完整 PCM（§6.4 L414）：Java 按实收对账失败即如实标记缺口。
            logger.warning(
                "【归档】%s 段收尾不完整，Java 侧将标记缺口 streamId=%d 声明=%d块/%d字节 排空=%s",
                self.direction, self.stream_id, self._chunks, self._bytes, flushed,
            )
        self._sent.clear()  # 已声明收尾：补块再不可能被采纳，立即释放缓存

    def pending_from(self, watermark: int) -> list[tuple[int, bytes]]:
        """按 owner 回告的收包水位取出待补发的块（§6.4 L411）。

        ``watermark`` 是 Java 实收的去重后块数；WS over TCP 保序，故水位之前不可能有空洞，
        只需补 ``chunkSeq >= watermark`` 的尾部块。已被 ``maxlen`` 淘汰的更早块无从补发——
        如实只返回能补的部分，剩余缺口由 ``audio.end`` 对账失败标记（§6.4 L414），绝不伪造。
        """
        return [(seq, data) for seq, data in self._sent if seq >= watermark]

    async def _accumulate(self, data: bytes) -> None:
        if not data:
            return
        # 摘要与字节数始终按"完整段"记账：超限后停止补存但对账口径不变，
        # 让 Java 对账失败从而如实报缺口，而不是伪报一个完整的截断段（§6.4 L413）。
        self._digest.update(data)
        self._bytes += len(data)
        if self._truncated:
            return
        if self._bytes > self._max_bytes:
            self._truncated = True
            logger.warning(
                "【归档】%s 段超上限 %d 字节，停止补存（不阻塞真实播放）streamId=%d",
                self.direction, self._max_bytes, self.stream_id,
            )
            return
        self._buf += data
        while len(self._buf) >= MAX_PCM_BYTES:
            await self._emit(bytes(self._buf[:MAX_PCM_BYTES]))
            del self._buf[:MAX_PCM_BYTES]

    async def _emit(self, chunk: bytes) -> None:
        await self._ch.send_pcm(self.stream_id, self._chunks, chunk)
        self._sent.append((self._chunks, chunk))  # 重连补块的有界尾部缓存（§6.4 L411）
        self._chunks += 1

    def _resample(self, frame: rtc.AudioFrame) -> bytes:
        """归一到本段声明的采样率；已一致则零拷贝直取字节（无重采样开销）。"""
        if frame.sample_rate == self.sample_rate and frame.num_channels == 1:
            return bytes(frame.data)
        if self._rs is None or self._rs_rate != frame.sample_rate:
            self._rs = rtc.AudioResampler(
                frame.sample_rate, self.sample_rate, num_channels=frame.num_channels
            )
            self._rs_rate = frame.sample_rate
        out = bytearray()
        for resampled in self._rs.push(frame):
            out += bytes(resampled.data)
        return bytes(out)


class PcmArchiver:
    """按方向管理音频段：分配不复用的 streamId、维护段序号、缓冲句首预卷。

    ``state`` 只需提供 ``snapshot_id``／``turn_seq``（鸭子类型，便于纯逻辑测试注入）；
    ``channel`` 只需 ``send``／``send_pcm``／``flush``。
    """

    def __init__(
        self,
        channel: Any,
        state: Any,
        *,
        user_rate: int,
        bot_rate: int,
        preroll_frames: int = PREROLL_FRAMES,
        user_max_bytes: int = USER_SEGMENT_MAX_BYTES,
        bot_max_bytes: int = BOT_SEGMENT_MAX_BYTES,
    ) -> None:
        self._ch = channel
        self._state = state
        self._user_rate = user_rate
        self._bot_rate = bot_rate
        self._user_max = user_max_bytes
        self._bot_max = bot_max_bytes
        self._ids = itertools.count(1)  # streamId 会话内不复用（§6.4 L411）
        self._seg_seq = {"user": 0, "bot": 0}
        self._user: PcmSegment | None = None
        self._bot: PcmSegment | None = None
        self._bots: dict[str, PcmSegment] = {}
        self._preroll: deque[rtc.AudioFrame] = deque(maxlen=preroll_frames)

    # ---- user 方向 ----
    async def begin_user(self, utterance_id: str) -> None:
        """用户开口（``START_OF_SPEECH``）：开新段并把预卷的句首帧补进去。"""
        await self.close_user()  # 上一段未收尾（轮次被白名单过滤等）：先如实收掉
        seg = self._new_segment("user", self._user_rate, utterance_id, None, self._user_max)
        self._user = seg
        await seg.start()
        for frame in self._preroll:
            await seg.write(frame)
        self._preroll.clear()

    async def feed_user(self, frame: rtc.AudioFrame) -> None:
        """喂一帧用户音频：有活动段则归档，否则进预卷环（等 ``START_OF_SPEECH`` 回补）。"""
        if self._user is not None:
            await self._user.write(frame)
        else:
            self._preroll.append(frame)

    async def close_user(self) -> None:
        """收尾当前 user 段（幂等）：无活动段即 no-op。"""
        seg, self._user = self._user, None
        if seg is not None:
            await seg.finish()

    # ---- bot 方向 ----
    async def begin_bot(self, response_id: str, *, turn_seq: int | None = None) -> None:
        """开始播报：同一 responseId 的多步（工具续答）各自成段，Java 侧汇入同一 buffer。"""
        await self.close_bot(response_id)
        seg = self._new_segment("bot", self._bot_rate, None, response_id, self._bot_max, turn_seq=turn_seq)
        self._bots[response_id] = seg
        self._bot = seg
        await seg.start()

    async def feed_bot(self, frame: rtc.AudioFrame, response_id: str | None = None) -> None:
        seg = self._bots.get(response_id) if response_id else self._bot
        if seg is not None:
            await seg.write(frame)

    async def close_bot(self, response_id: str | None = None) -> None:
        """收尾当前 bot 段（幂等）。按 responseId 收尾，避免旧响应取消时关闭下一轮的段。"""
        seg = self._bots.pop(response_id, None) if response_id else self._bot
        if seg is self._bot:
            self._bot = None
        if seg is not None:
            self._bots = {rid: other for rid, other in self._bots.items() if other is not seg}
        if seg is not None:
            await seg.finish()

    def resend_missing(self, watermarks: dict[int, int]) -> list[tuple[int, int, bytes]]:
        """按 ``session.resync`` 回告的各流收包水位，取出**在途段**待补发的块（§6.4 L411）。

        只覆盖未收尾的活动段：已收尾段的 ``audio.end`` 已声明、Java 侧已移除该段，补发只会被当孤儿帧丢弃。
        水位缺失（owner 无此流）意味着描述符尚未送达——它仍在发送队列里，重连后会连同本段 PCM
        照常写出；或是 Java 已拒收该段（在途段超限）／holder≠owner（音频不进中继，§5.2 L335）——
        三种情况补发都无用，故如实不补，缺口由对账标记（§6.4 L414）。

        返回 ``(streamId, chunkSeq, pcm)`` 三元组，由调用方逐个 ``send_pcm`` 重发；Java 侧按
        ``chunkSeq`` 幂等去重（内容相同即忽略），故与队列里尚未写出的块重叠也无害。
        """
        out: list[tuple[int, int, bytes]] = []
        for seg in (self._user, *self._bots.values()):
            if seg is None:
                continue
            watermark = watermarks.get(seg.stream_id)
            if watermark is None:
                logger.info(
                    "【归档】owner 无 streamId=%d 的收包水位，不补块（描述符未送达或音频不进中继）",
                    seg.stream_id,
                )
                continue
            out.extend((seg.stream_id, seq, data) for seq, data in seg.pending_from(watermark))
        return out

    async def aclose(self) -> None:
        """会话收尾：把两个方向未结束的段如实收掉（不伪造完整性）。"""
        await self.close_user()
        for response_id in list(self._bots):
            await self.close_bot(response_id)
        self._preroll.clear()

    def _new_segment(
        self, direction: str, rate: int, utterance_id: str | None, response_id: str | None,
        max_bytes: int, *, turn_seq: int | None = None,
    ) -> PcmSegment:
        seq = self._seg_seq[direction]
        self._seg_seq[direction] = seq + 1
        return PcmSegment(
            channel=self._ch,
            stream_id=next(self._ids),
            direction=direction,
            sample_rate=rate,
            turn_seq=turn_seq if turn_seq is not None else getattr(self._state, "turn_seq", 0),
            segment_seq=seq,
            utterance_id=utterance_id,
            response_id=response_id,
            max_bytes=max_bytes,
        )
