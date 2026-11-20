package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 裸音频流播放器（异步队列式）
 * <br />
 * 面向不经过 TtsClient 的场景：外部音频源（如端到端大模型流式输出的 PCM 音频）
 * 通过 {@link #write(byte[])} 非阻塞入队，由内部发送线程统一完成
 * <b>重采样 → 20ms 分帧 → 实时节奏控制</b> 后推送到 Asterisk 通道。
 * <br />
 * <b>与 {@link MediaStreamSession#play} 的区别：</b>
 * <ul>
 *   <li>play()：一次语句的同步阻塞播放，播完即结束</li>
 *   <li>MediaStreamPlayer：长生命周期的连续音频流，随时写入随时播放，
 *       支持 {@link #clearQueue()} 即时丢弃未播数据实现打断（barge-in）</li>
 * </ul>
 * <br />
 * <b>背压策略</b>：缓冲区有上限（按毫秒数折算字节数），溢出时丢弃最旧数据，
 * 优先保证实时性（语音机器人场景下旧数据已无播放价值）。
 * <br />
 * 注意：同一通道上 {@link MediaStreamSession#play} 与本播放器的音频会相互交叠，
 * 业务方应串行使用（先播完提示音再启用播放器）。
 *
 * @author mr.g
 */
@Slf4j
public class MediaStreamPlayer implements AutoCloseable {

    /** 默认缓冲上限（毫秒），超过则丢弃最旧数据 */
    public static final int DEFAULT_MAX_BUFFER_MS = 5000;

    private final AudioSocketConnection connection;
    private final String uniqueId;
    private final PcmResampler resampler;
    private final LinkedBlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
    private final AtomicInteger bufferedBytes = new AtomicInteger(0);
    private final int maxBufferBytes;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean idle = new AtomicBoolean(true);

    MediaStreamPlayer(AudioSocketConnection connection, String uniqueId, int sourceSampleRate, int maxBufferMs) {
        this.connection = connection;
        this.uniqueId = uniqueId;
        this.resampler = new PcmResampler(sourceSampleRate, AudioSocketProtocol.SAMPLE_RATE);
        this.maxBufferBytes = Math.max(sourceSampleRate * 2 * maxBufferMs / 1000, AudioSocketProtocol.FRAME_BYTES * 8);
    }

    void start() {
        ThreadUtil.execute(this::sendLoop);
    }

    /**
     * 非阻塞写入一段 PCM 音频（任意长度）
     *
     * @param pcm 源采样率的 16 位线性单声道 PCM
     * @return false=播放器已停止或连接已关闭
     */
    public boolean write(byte[] pcm) {
        return write(pcm, 0, pcm.length);
    }

    /**
     * 非阻塞写入一段 PCM 音频（任意长度）
     */
    public boolean write(byte[] pcm, int off, int len) {
        if (!running.get() || connection.isClosed() || len <= 0) {
            return false;
        }
        byte[] copy = Arrays.copyOfRange(pcm, off, off + len);
        // 缓冲溢出时丢弃最旧数据，保证实时性
        while (bufferedBytes.get() + len > maxBufferBytes) {
            byte[] dropped = queue.poll();
            if (dropped == null) {
                break;
            }
            bufferedBytes.addAndGet(-dropped.length);
        }
        queue.offer(copy);
        bufferedBytes.addAndGet(len);
        return true;
    }

    /**
     * 清空队列中尚未播放的音频（打断场景：丢弃旧音频后可立即写入新音频）
     */
    public void clearQueue() {
        queue.clear();
        bufferedBytes.set(0);
    }

    /**
     * 是否空闲（队列为空且未在发送）
     */
    public boolean isIdle() {
        return idle.get() && queue.isEmpty();
    }

    /**
     * 停止播放器（停止后不可再写入）
     */
    public void stop() {
        running.set(false);
        clearQueue();
    }

    public boolean isStopped() {
        return !running.get();
    }

    private void sendLoop() {
        byte[] acc = new byte[AudioSocketProtocol.FRAME_BYTES];
        int accLen = 0;
        long nextSendTime = System.currentTimeMillis();
        try {
            while (running.get() && !connection.isClosed()) {
                byte[] chunk;
                try {
                    chunk = queue.poll(50, TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (chunk == null) {
                    idle.set(true);
                    continue;
                }
                idle.set(false);
                bufferedBytes.addAndGet(-chunk.length);

                // 数据间隔过长时对齐时钟，避免积压后的突发快放
                if (System.currentTimeMillis() - nextSendTime > 1000) {
                    nextSendTime = System.currentTimeMillis();
                }

                byte[] pcm = resampler.process(chunk, 0, chunk.length);
                int off = 0;
                while (off < pcm.length && running.get() && !connection.isClosed()) {
                    int n = Math.min(AudioSocketProtocol.FRAME_BYTES - accLen, pcm.length - off);
                    System.arraycopy(pcm, off, acc, accLen, n);
                    accLen += n;
                    off += n;
                    if (accLen == AudioSocketProtocol.FRAME_BYTES) {
                        connection.sendAudio(acc, 0, accLen);
                        accLen = 0;
                        nextSendTime = pace(nextSendTime);
                    }
                }
            }
        } catch (IOException e) {
            if (running.get()) {
                log.warn("裸音频流发送异常[通道={}]==>>{}", uniqueId, e.getMessage());
            }
        }
    }

    /**
     * 实时节奏控制：每 20ms 发送一帧
     */
    private long pace(long nextSendTime) {
        long sleep = nextSendTime - System.currentTimeMillis();
        if (sleep > 0) {
            ThreadUtil.safeSleep(sleep);
        }
        if (System.currentTimeMillis() - nextSendTime > 1000) {
            return System.currentTimeMillis() + AudioSocketProtocol.FRAME_MS;
        }
        return nextSendTime + AudioSocketProtocol.FRAME_MS;
    }

    @Override
    public void close() {
        stop();
    }

}
