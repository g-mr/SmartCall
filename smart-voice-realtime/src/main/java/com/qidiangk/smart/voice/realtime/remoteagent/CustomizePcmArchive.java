package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;
import com.qidiangk.smart.voice.realtime.media.AudioArchiveBuffer;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * customize 轮次 PCM 归档汇聚点（方案 §6.4）：按 {@code audio.start} 描述符登记段、按 {@code streamId} 归集二进制帧、
 * 按 {@code audio.end} 声明的块数／字节数／内容摘要对账，产出交 jar 既有 {@code record()} 链路留档。
 * <p>
 * <b>生命周期</b>：per-sessionId，随 {@link RemoteAgentContext} 跨 generation 存活——转人工回切后新代次会话与
 * 同一媒体策略据此共享同一段归档状态，不因代次重建丢留档。
 * <p>
 * <b>为何只在 holder==owner 时有数据</b>：PCM 二进制帧<b>绝不进 Redis 中继</b>（§5.2 L335「音频不经此路」，
 * 至多一次投递对音频不可恢复），故 {@link ws.CustomizeWsBinder#onHolderBinary} 仅在本节点即 owner 时本地投递。
 * holder≠owner 时描述符（文本帧）仍经中继到达、PCM 帧不到，{@code audio.end} 对账必然失败并据实标记缺口——
 * jar 侧 {@code record()} 得到空 PCM 与 {@code incomplete=true}，只留转写文本，<b>绝不伪造完整 PCM</b>（§6.4 L414）。
 * 整通录音主档始终是 Asterisk MixMonitor（§6.4 L419），本类只是轮次级补充留档。
 * <p>
 * <b>有界性</b>（§6.4 L413）：复用 jar {@link AudioArchiveBuffer}，按实际格式限制为 user 20s／bot 60s
 * 的字节数，超限保留已有前缀并标记缺口、停止补存，<b>不阻塞真实音频播放</b>；在单段容量之上还有<b>会话级（默认
 * 8MiB）与节点级（默认 256MiB）两道可配置总量硬顶</b>（{@link #configureBudget}）——单段容量约束单段、会话硬顶约束
 * 一路通话的两方向持有量之和、节点硬顶（{@link #NODE_RESERVED} 跨本 JVM 所有并发会话）杜绝多路并发把堆撑爆，任一
 * 超限同样立即标记缺口并停止补存该段而不阻塞播放；在途未收尾段数亦有上限，
 * 对端不按段收尾时拒绝新段登记而非无界持有。重复块去重只持有<b>每块 32 字节摘要</b>（不复制 PCM 本体），
 * 且段内累计字节一旦触顶即停记摘要——此时缓冲必已截断并标记缺口，去重精度不再影响结论，故对端异常灌帧
 * 也不会让摘要表无界增长。
 * <p>
 * 线程安全：帧由 WS／中继线程写入、drain 由 jar 控制线程取出，故段内状态按段对象串行化，缓冲复用 jar 的同步实现，
 * 缺口标记与「最近一次 drain」的配对由本类 {@code synchronized} 保证（与 {@link AudioArchiveBuffer#drainedIncomplete()} 同语义）。
 *
 * @author mr.g
 */
@Slf4j
public final class CustomizePcmArchive {

    /** 在途未收尾段上限：user／bot 各一段即够，余量容忍收尾迟到；超限拒绝新段登记，杜绝描述符泄漏导致无界持有。 */
    private static final int MAX_OPEN_SEGMENTS = 4;
    private static final String DIRECTION_USER = "user";
    private static final String DIRECTION_BOT = "bot";
    private static final String SHA_256 = "SHA-256";

    /** 会话归档缓冲上限默认值：8MiB（§6.4 L413）。 */
    private static final long DEFAULT_SESSION_MAX_BYTES = 8L * 1024 * 1024;
    /** 节点归档缓冲上限默认值：256MiB（§6.4 L413）——跨本 JVM 所有并发会话的归档持有量硬顶。 */
    private static final long DEFAULT_NODE_MAX_BYTES = 256L * 1024 * 1024;
    /** 会话级归档缓冲上限（字节，可配置）：单会话 user+bot 两方向持有量之和的硬顶。 */
    private static volatile long sessionMaxBytes = DEFAULT_SESSION_MAX_BYTES;
    /** 节点级归档缓冲上限（字节，可配置）：本 JVM 所有并发会话归档持有量之和的硬顶。 */
    private static volatile long nodeMaxBytes = DEFAULT_NODE_MAX_BYTES;
    /** 节点级已预占归档字节（跨所有会话实例）：{@link #accountStored} 预占、{@code drain*}/{@link #clear()} 归还。 */
    private static final AtomicLong NODE_RESERVED = new AtomicLong(0);

    private final int userMaxBytes;
    private final int botMaxBytes;
    private final AudioArchiveBuffer userBuffer;
    private final AudioArchiveBuffer botBuffer;

    public CustomizePcmArchive() { this(8000, 8000); }
    public CustomizePcmArchive(int inputSampleRate, int outputSampleRate) {
        if (inputSampleRate <= 0 || outputSampleRate <= 0 || inputSampleRate > 192000 || outputSampleRate > 192000) {
            throw new IllegalArgumentException("归档采样率非法");
        }
        userMaxBytes = Math.multiplyExact(inputSampleRate, 20 * 2);
        botMaxBytes = Math.multiplyExact(outputSampleRate, 60 * 2);
        userBuffer = new AudioArchiveBuffer(userMaxBytes);
        botBuffer = new AudioArchiveBuffer(botMaxBytes);
    }
    /** streamId → 在途段（streamId 在一个逻辑会话内不复用，§6.4 L411）。 */
    private final Map<Long, Segment> segments = new ConcurrentHashMap<>();
    /** 本次 drain 之前累计的缺口（对账失败／重复块内容不符），drain 时并入并复位。 */
    private final AtomicBoolean userGap = new AtomicBoolean(false);
    private final AtomicBoolean botGap = new AtomicBoolean(false);
    /** 最近一次 drain 的完整性，与该次返回数据对应（jar 先 drain 再读 incomplete）。 */
    private boolean userDrainedGap = false;
    private boolean botDrainedGap = false;
    /** 本会话各方向缓冲当前持有字节（与对应 {@link AudioArchiveBuffer} 内部 size 镜像）：会话/节点预算判定与归还依据。 */
    private final AtomicLong userHeld = new AtomicLong(0);
    private final AtomicLong botHeld = new AtomicLong(0);

    /**
     * 登记音频段描述符（{@code audio.start}）。段必须先声明后收帧：无描述符的帧按孤儿丢弃（信任边界，§6.4 L409）。
     * streamId 复用视为对端违约，保留原段不覆盖。
     * <p>
     * {@code synchronized}：在途段上限的检查与登记必须原子，否则并发描述符可越过 {@link #MAX_OPEN_SEGMENTS}。
     */
    public synchronized void onDescriptor(ControlMessages.AudioStart start) {
        if (start == null || start.getStreamId() <= 0L) {
            return;
        }
        Boolean user = directionOf(start.getDirection());
        if (user == null) {
            // 信任边界 fail-closed：方向只认 user／bot，非法即拒（§6.3 L403「帧非法立即拒绝」）。
            // 绝不把未知值猜成 bot——错方向的 PCM 会污染另一个方向的轮次留档，比丢一段更糟。
            log.warn("[PcmArchive] 描述符方向非法，忽略: streamId={} direction={}", start.getStreamId(), start.getDirection());
            return;
        }
        if (segments.size() >= MAX_OPEN_SEGMENTS) {
            log.warn("[PcmArchive] 在途音频段达上限({})，忽略新描述符: streamId={}", MAX_OPEN_SEGMENTS, start.getStreamId());
            return;
        }
        Segment segment = new Segment(user, user ? userMaxBytes : botMaxBytes);
        if (segments.putIfAbsent(start.getStreamId(), segment) != null) {
            log.warn("[PcmArchive] streamId 重复声明(会话内不应复用)，保留原段: streamId={}", start.getStreamId());
        }
    }

    /** 解析方向（大小写不敏感）：{@code user}→TRUE、{@code bot}→FALSE、其余（含空／未知值）→{@code null} 表示非法。 */
    private static Boolean directionOf(String direction) {
        if (DIRECTION_USER.equalsIgnoreCase(direction)) {
            return Boolean.TRUE;
        }
        return DIRECTION_BOT.equalsIgnoreCase(direction) ? Boolean.FALSE : null;
    }

    /**
     * 归集一个 PCM 帧。重复块内容相同则幂等忽略、不同则拒绝该段并标记缺口（§6.4 L412）；
     * 已拒绝或无描述符的帧一律丢弃。缺块不在本方法判定——由 {@code audio.end} 的块数／字节数对账兜住。
     * <p>
     * 去重按 <b>chunkSeq 全量记账</b>而非只记最后一块：断线重发可能补来<b>非紧邻</b>的旧块（如 0,1,0），
     * 只比对上一块会把它当新块二次追加——缓冲里出现重复音频、块数与摘要同时失真，一段本可完整的留档
     * 反被判成缺口。比对用每块 32 字节 SHA-256（不复制 PCM 本体），故内存与段容量同阶且有界。
     */
    public void onFrame(long streamId, long chunkSeq, byte[] pcm) {
        if (pcm == null || pcm.length == 0) {
            return;
        }
        Segment segment = segments.get(streamId);
        if (segment == null) {
            log.debug("[PcmArchive] 丢弃无描述符 PCM 帧: streamId={} bytes={}", streamId, pcm.length);
            return;
        }
        synchronized (segment) {
            if (segment.rejected) {
                return;
            }
            byte[] sha = segment.truncated ? null : sha256(pcm);
            byte[] seen = (sha != null) ? segment.chunkSha.putIfAbsent(chunkSeq, sha) : null;
            if (sha != null && seen != null) {
                if (Arrays.equals(seen, sha)) {
                    return; // 重连补发同一块：内容相同即幂等忽略
                }
                segment.rejected = true;
                log.warn("[PcmArchive] 重复块内容不符，拒绝该段: streamId={} chunkSeq={}", streamId, chunkSeq);
            } else {
                segment.chunks++;
                segment.bytes += pcm.length;
                // 摘要按完整段记账（即便因预算超限停止补存），令 audio.end 对账据实反映缺口而非伪报完整；
                // 摘要更新与缓冲追加同在段锁内，保证两者字节顺序严格一致（对账才有意义）。
                segment.digest.update(pcm);
                if (archiveBudgetExceeded(pcm.length)) {
                    // 会话（默认 8MiB）或节点（默认 256MiB）归档缓冲超限（§6.4 L413）：立即标记缺口并停止补存该段——
                    // 缓冲不再追加，但绝不阻塞真实音频播放（轮次留档只是补充，整通主档始终是 MixMonitor，L419）。
                    segment.truncated = true;
                    segment.chunkSha.clear();
                    markGap(segment);
                } else {
                    (segment.user ? userBuffer : botBuffer).append(pcm);
                    accountStored(segment, pcm.length);
                    if (segment.bytes >= segment.maxBytes) {
                        // 触顶即停记去重摘要：缓冲必已截断并标记缺口，去重精度不再改变结论，
                        // 停记才能杜绝异常灌帧把摘要表撑成无界（§6.4 L413）。
                        segment.truncated = true;
                        segment.chunkSha.clear();
                    }
                }
            }
        }
        if (segment.rejected) {
            markGap(segment);
        }
    }

    /**
     * 段收尾对账（{@code audio.end}）：块数、字节数、内容摘要三者全符才算完整；任一不符即标记缺口。
     * 描述符到达而 PCM 从未到达（holder≠owner）在此表现为字节数 0≠声明值，据实标记而非静默当作完整。
     */
    public void onEnd(ControlMessages.AudioEnd end) {
        if (end == null) {
            return;
        }
        Segment segment = segments.remove(end.getStreamId());
        if (segment == null) {
            log.debug("[PcmArchive] 收到未登记段的收尾声明，忽略: streamId={}", end.getStreamId());
            return;
        }
        synchronized (segment) {
            String actual = HexFormat.of().formatHex(segment.digest.digest());
            if (segment.rejected) {
                markGap(segment);
                return;
            }
            boolean reconciled = segment.chunks == end.getChunks()
                    && segment.bytes == end.getByteCount()
                    && Fc.isNotBlank(end.getSha256())
                    && actual.equalsIgnoreCase(end.getSha256());
            if (!reconciled) {
                log.warn("[PcmArchive] 音频段对账不符，标记缺口: streamId={} 块数={}/{} 字节={}/{} 摘要相符={}",
                        end.getStreamId(), segment.chunks, end.getChunks(), segment.bytes, end.getByteCount(),
                        actual.equalsIgnoreCase(end.getSha256()));
                markGap(segment);
            }
        }
    }

    /**
     * 在途未收尾段的收包水位（§6.4 L411「连接重建后先对账 descriptor 与收包水位，再补发有界缓存中的缺块」）。
     * <p>
     * 只报 {@link #segments} 里的<b>在途</b>段：{@code audio.end} 到达即移除段并完成对账，此后补来的帧只会被当孤儿丢弃，
     * 报出去反而诱使对端白补。水位取 {@code chunks}（去重后实收块数）——WS over TCP 保序，故水位之前不可能有空洞，
     * 对端只需补 {@code chunkSeq >= chunks} 的尾部块。holder≠owner 时 PCM 从不抵达本节点（音频不进中继，§5.2 L335），
     * 水位恒为 0，对端全量重发亦无用——该场景由 {@code audio.end} 对账失败如实标缺口（§6.4 L414），不在此伪造。
     */
    public List<ControlMessages.AudioWatermark> audioWatermarks() {
        List<ControlMessages.AudioWatermark> marks = new ArrayList<>(segments.size());
        for (Map.Entry<Long, Segment> entry : segments.entrySet()) {
            Segment segment = entry.getValue();
            long chunks;
            synchronized (segment) {
                chunks = segment.chunks;
            }
            marks.add(new ControlMessages.AudioWatermark().setStreamId(entry.getKey()).setChunks(chunks));
        }
        return marks;
    }

    /** 取出并清空用户音频留档（jar 在用户转写到达时调用，与 DashScope 同一 drain 语义）。 */
    public synchronized byte[] drainUser() {
        byte[] pcm = userBuffer.drain();
        NODE_RESERVED.addAndGet(-userHeld.getAndSet(0)); // 缓冲已清空，归还本方向占用的节点预算
        userDrainedGap = userBuffer.drainedIncomplete() || userGap.getAndSet(false);
        return pcm;
    }

    /** 取出并清空模型音频留档（jar 在播放完成时调用）。 */
    public synchronized byte[] drainBot() {
        byte[] pcm = botBuffer.drain();
        NODE_RESERVED.addAndGet(-botHeld.getAndSet(0)); // 缓冲已清空，归还本方向占用的节点预算
        botDrainedGap = botBuffer.drainedIncomplete() || botGap.getAndSet(false);
        return pcm;
    }

    /** 最近一次 {@link #drainUser()} 的完整性。 */
    public synchronized boolean isUserIncomplete() {
        return userDrainedGap;
    }

    /** 最近一次 {@link #drainBot()} 的完整性。 */
    public synchronized boolean isBotIncomplete() {
        return botDrainedGap;
    }

    /** 释放会话资源时清空在途段与缓冲（终态清理，§7.4 L487）。 */
    public synchronized void clear() {
        segments.clear();
        userBuffer.clear();
        botBuffer.clear();
        NODE_RESERVED.addAndGet(-userHeld.getAndSet(0));
        NODE_RESERVED.addAndGet(-botHeld.getAndSet(0));
        userGap.set(false);
        botGap.set(false);
        userDrainedGap = false;
        botDrainedGap = false;
    }

    private void markGap(Segment segment) {
        (segment.user ? userGap : botGap).set(true);
    }

    /**
     * 会话（{@link #sessionMaxBytes}）或节点（{@link #nodeMaxBytes}）归档缓冲是否已无空间再容纳 {@code len} 字节
     * （§6.4 L413，可配置）。只读软判定：跨会话并发下至多短暂越过硬顶一帧的量，作为内存护栏足够（非精确配额），
     * 换来的是无锁、不与段锁／缓冲锁产生锁序耦合。
     */
    private boolean archiveBudgetExceeded(int len) {
        if (userHeld.get() + botHeld.get() + len > sessionMaxBytes) {
            return true;
        }
        return NODE_RESERVED.get() + len > nodeMaxBytes;
    }

    /**
     * 记账本段实存字节：{@link AudioArchiveBuffer} 自身 cap 到单段上限，实存可能少于请求，故按 {@code held} 镜像
     * 的剩余空间取实际写入量，同步累加会话持有量与节点预占（{@link #NODE_RESERVED}）——归还时按同一计数扣减，不会漂移。
     */
    private void accountStored(Segment segment, int requested) {
        AtomicLong held = segment.user ? userHeld : botHeld;
        int bufferMax = segment.user ? userMaxBytes : botMaxBytes;
        int stored = (int) Math.min(requested, Math.max(0L, bufferMax - held.get()));
        if (stored > 0) {
            held.addAndGet(stored);
            NODE_RESERVED.addAndGet(stored);
        }
    }

    /**
     * 配置归档内存上限（部署级，启动时由 {@code CustomizeArchiveProperties} 依 nacos 配置驱动一次）。非正值回退默认，
     * 杜绝 misconfig 把护栏设成 0 而令所有留档立即判缺口。
     */
    public static void configureBudget(long sessionMax, long nodeMax) {
        sessionMaxBytes = sessionMax > 0 ? sessionMax : DEFAULT_SESSION_MAX_BYTES;
        nodeMaxBytes = nodeMax > 0 ? nodeMax : DEFAULT_NODE_MAX_BYTES;
    }

    /** 测试隔离：节点预算计数与上限复位到默认（生产由 {@link #configureBudget} 在启动时设定，会话经 {@code drain*}/{@link #clear()} 归还）。 */
    static void resetBudgetForTest() {
        NODE_RESERVED.set(0);
        sessionMaxBytes = DEFAULT_SESSION_MAX_BYTES;
        nodeMaxBytes = DEFAULT_NODE_MAX_BYTES;
    }

    /** 一个在途音频段的对账状态（按段对象串行化；持有每块 32 字节摘要以供重复块内容比对，内存有界）。 */
    private static final class Segment {
        private final boolean user;
        private final MessageDigest digest;
        /** 单段字节上限（与所属方向的 {@link AudioArchiveBuffer} 同值）：触顶后停记去重摘要。 */
        private final int maxBytes;
        /** chunkSeq → 该块 SHA-256（32 字节）：任意序号的重复块都能比对内容，不只紧邻的那一块。 */
        private final Map<Long, byte[]> chunkSha = new HashMap<>();
        private long chunks;
        private long bytes;
        private boolean truncated;
        private boolean rejected;

        private Segment(boolean user, int maxBytes) {
            this.user = user;
            this.maxBytes = maxBytes;
            try {
                this.digest = MessageDigest.getInstance(SHA_256);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("JVM 缺少 SHA-256 实现", e);
            }
        }
    }

    /** 单块内容摘要（32 字节）：只用于重复块「相同则忽略、不同则拒绝」的比对，不替代整段对账摘要。 */
    private static byte[] sha256(byte[] pcm) {
        try {
            return MessageDigest.getInstance(SHA_256).digest(pcm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 缺少 SHA-256 实现", e);
        }
    }
}
