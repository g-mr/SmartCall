package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.thread.ThreadUtil;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 匀速音频投喂器（通用媒体工具）
 * <br/>
 * 厂商中立的底层媒体流处理组件，解决“音频突发到达 → 话机丢字/快放”问题：
 * <ul>
 *   <li>音频源（如端到端大模型流式输出）以突发方式到达（生成段之间有空窗），直接写入播放发送端会在空窗后
 *       突发追赶灌入，电话端对非等时流容忍度有限，表现为丢字/跳词</li>
 *   <li>本投喂器按固定节拍（默认 20ms/帧）从缓冲取一帧写入下游 {@link FrameSink}，输出始终为等时流</li>
 *   <li>缓冲空窗期补静音帧，保持下游时钟连续不漂移</li>
 * </ul>
 * <br/>
 * 常与 {@link MediaStreamPlayer} 搭配：{@code new AudioPacer(sampleRate, frameMs, player::write)}，
 * 由投喂器负责节奏控制，播放器负责重采样与发送。
 * <br/>
 * 线程安全：{@link #offer(byte[])} 为无锁入队，可由任意生产者线程并发调用；
 * 投喂循环运行在独立守护线程（Hutool ThreadUtil 创建）。
 *
 * @author mr.g
 */
@Slf4j
public class AudioPacer {

    /**
     * 帧写入下游（播放器），返回是否被接受
     */
    @FunctionalInterface
    public interface FrameSink {
        boolean write(byte[] frame);
    }

    // ─────────────────────────── 实例字段 ───────────────────────────

    /** 一帧字节数 = 采样率 × 2字节 × 帧时长ms / 1000 */
    private final int frameBytes;
    /** 帧时长（ms） */
    private final long frameMs;
    /** 下游写入端（播放器） */
    private final FrameSink sink;

    /** 待投喂音频块队列（音频源突发写入，投喂线程匀速消费） */
    private final ConcurrentLinkedQueue<byte[]> pending = new ConcurrentLinkedQueue<>();
    /**
     * 待投喂块数（近似计数，用于容量上限判定）。
     * ConcurrentLinkedQueue.size() 为 O(n)，热路径不可用，故以 AtomicInteger 独立维护。
     */
    private final AtomicInteger pendingBlocks = new AtomicInteger();
    /**
     * 待投喂队列容量上限（块）：正常 20ms 节拍消费下永远触不到，
     * 仅在投喂线程被长时间卡住（GC/调度抖动/下游阻塞）时兜底，防止突发写入撑爆内存。
     */
    private static final int MAX_PENDING_BLOCKS = 1000;
    /** 跨帧拼接残余缓冲 */
    private final ByteArrayOutputStream carry = new ByteArrayOutputStream();
    /** 投喂器运行标志 */
    private final AtomicBoolean running = new AtomicBoolean(false);
    /** 投喂线程 */
    private volatile Thread thread;

    /** 已投喂下游的字节数（对账用） */
    @Getter
    private final AtomicLong playedBytes = new AtomicLong();
    /** 写入被拒绝丢弃的帧数（诊断丢字用） */
    @Getter
    private final AtomicLong droppedFrames = new AtomicLong();
    /** 写入被拒绝丢弃的字节数（诊断丢字用） */
    @Getter
    private final AtomicLong droppedBytes = new AtomicLong();
    /** 最近一次投喂真实音频帧的时间戳（ms，静音补帧不计），从未投喂为 0 */
    @Getter
    private volatile long lastRealFrameAt;

    /**
     * @param sampleRate 音频采样率（Hz）
     * @param frameMs    帧时长（ms），常用 20
     * @param sink       下游写入端（如播放器 write）
     */
    public AudioPacer(int sampleRate, int frameMs, FrameSink sink) {
        this.frameBytes = sampleRate * 2 * frameMs / 1000;
        this.frameMs = frameMs;
        this.sink = sink;
    }

    // ─────────────────────────── 生命周期 ───────────────────────────

    /**
     * 启动投喂线程（幂等）
     *
     * @param name 线程名后缀（建议传通道名，便于日志定位）
     */
    public void start(String name) {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        thread = ThreadUtil.newThread(this::loop, "audio-pacer-" + name, true);
        thread.start();
    }

    /**
     * 停止投喂线程（幂等）
     */
    public void stop() {
        running.set(false);
        Thread t = thread;
        if (Fc.notNull(t)) {
            ThreadUtil.interrupt(t, false);
        }
    }

    // ─────────────────────────── 数据通道 ───────────────────────────

    /**
     * 投递一块音频（生产者线程无锁入队，非阻塞）
     */
    public void offer(byte[] pcm) {
        if (Fc.isNull(pcm) || pcm.length == 0) {
            return;
        }
        // 容量兜底：投喂线程长时间卡住时丢弃最新块，防止 pending 无界膨胀（正常节拍下永不触发）
        if (pendingBlocks.get() >= MAX_PENDING_BLOCKS) {
            droppedFrames.incrementAndGet();
            droppedBytes.addAndGet(pcm.length);
            log.warn("[AudioPacer] 待投喂队列超上限({}块), 丢弃 {} 字节(投喂线程疑似卡住)", MAX_PENDING_BLOCKS, pcm.length);
            return;
        }
        pending.offer(pcm);
        pendingBlocks.incrementAndGet();
    }

    /**
     * 清空待投喂缓冲与拼接残余（打断时调用）
     */
    public void clear() {
        pending.clear();
        pendingBlocks.set(0);
        synchronized (carry) {
            carry.reset();
        }
    }

    /** 待投喂缓冲是否为空 */
    public boolean isEmpty() {
        return pending.isEmpty() && carrySize() == 0;
    }

    // ─────────────────────────── 投喂循环 ───────────────────────────

    private void loop() {
        long next = System.currentTimeMillis();
        try {
            while (running.get()) {
                byte[] frame = takeFrame();
                if (sink.write(frame)) {
                    playedBytes.addAndGet(frameBytes);
                } else {
                    // 下游写入被拒 = 播放器已停止或 AudioSocket 连接已关闭（MediaStreamPlayer.write 仅在
                    // running=false/connection.isClosed() 时返回 false，属不可恢复终态，背压场景是丢最旧帧仍返回 true）。
                    // 此时立即结束投喂循环并清空缓冲，杜绝挂断后仍持续向已关闭管道补静音帧、每 20ms 刷屏“帧写入下游被拒绝”日志。
                    droppedFrames.incrementAndGet();
                    droppedBytes.addAndGet(frameBytes);
                    running.set(false);
                    clear();
                    log.info("[AudioPacer] 下游已关闭(播放器停止/媒体流断开), 停止匀速投喂, 丢弃末帧 {} 字节", frameBytes);
                    break;
                }
                next += frameMs;
                long sleep = next - System.currentTimeMillis();
                // 严重滞后（如 GC、线程调度抖动）时对齐时钟，避免积压后的追赶投喂
                if (sleep < -1000) {
                    next = System.currentTimeMillis();
                    continue;
                }
                if (sleep > 0) {
                    ThreadUtil.sleep(sleep);
                }
            }
        } catch (Exception e) {
            log.warn("[AudioPacer] 匀速投喂器异常退出==>>{}", e.getMessage());
        }
        log.debug("[AudioPacer] 匀速投喂器结束");
    }

    /**
     * 取一帧定长 PCM：优先真实音频，缓冲不足补静音（维持等时流）
     */
    private byte[] takeFrame() {
        drainToCarry();
        int n;
        synchronized (carry) {
            n = Math.min(carry.size(), frameBytes);
        }
        if (n > 0) {
            lastRealFrameAt = System.currentTimeMillis();
        }
        byte[] frame;
        if (n == frameBytes) {
            frame = drainFromCarry(n);
        } else {
            // 缓冲不足一帧：真实数据 + 静音补齐，避免下游时钟漂移
            frame = new byte[frameBytes];
            if (n > 0) {
                System.arraycopy(drainFromCarry(n), 0, frame, 0, n);
            }
        }
        return frame;
    }

    /** 把待播队列中的块全部拼入残余缓冲 */
    private void drainToCarry() {
        byte[] block;
        while ((block = pending.poll()) != null) {
            pendingBlocks.decrementAndGet();
            synchronized (carry) {
                carry.write(block, 0, block.length);
            }
        }
    }

    /** 从残余缓冲取出指定字节数 */
    private byte[] drainFromCarry(int n) {
        synchronized (carry) {
            byte[] all = carry.toByteArray();
            carry.reset();
            if (n >= all.length) {
                return all;
            }
            carry.write(all, n, all.length - n);
            return Arrays.copyOf(all, n);
        }
    }

    private int carrySize() {
        synchronized (carry) {
            return carry.size();
        }
    }
}
