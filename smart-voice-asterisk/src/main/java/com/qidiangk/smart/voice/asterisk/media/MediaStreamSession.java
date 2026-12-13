package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.utils.WavStreamWriter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 实时媒体流会话
 *
 * @author mr.g
 */
@Slf4j
public class MediaStreamSession implements AutoCloseable {

    private final AudioSocketConnection connection;
    private final String uniqueId;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /** 裸音频监听器（可同时挂载多个，各自独立接收全量音频） */
    private final List<Consumer<byte[]>> rawAudioListeners = new CopyOnWriteArrayList<>();

    /** 本会话创建的裸音频播放器（会话关闭时统一释放） */
    private final List<MediaStreamPlayer> players = new CopyOnWriteArrayList<>();

    /** 当前播放的停止标志 */
    private volatile AtomicBoolean playStopFlag;

    public MediaStreamSession(AudioSocketConnection connection, String uniqueId) {
        this.connection = connection;
        this.uniqueId = uniqueId;
        connection.setAudioListener(this::onAudio);
        connection.setCloseListener(this::onConnectionClosed);
        // 会话建立即投喂静音保活：首帧模型音频到达前 Asterisk 侧 poll 超时会断流
        Thread keepAlive = new Thread(this::keepAliveLoop, "audiosocket-keepalive-" + uniqueId);
        keepAlive.setDaemon(true);
        keepAlive.start();
    }

    /**
     * 空闲保活：无播放器/播放器空闲且无同步播放时，按 20ms 节拍投喂静音帧，
     * 避免首帧前或播报间隙被 Asterisk AudioSocket poll 超时切断媒体流。
     */
    private void keepAliveLoop() {
        byte[] silence = new byte[AudioSocketProtocol.FRAME_BYTES];
        while (!isClosed()) {
            // 连接上 40ms 无任何发送（首帧前/播报间隙/播放线程异常）即补静音帧，防 Asterisk poll 超时断流
            if (playStopFlag == null
                    && System.currentTimeMillis() - connection.lastSendAt() >= 2 * AudioSocketProtocol.FRAME_MS) {
                try {
                    connection.sendAudio(silence, 0, silence.length);
                } catch (IOException e) {
                    return;
                }
            }
            ThreadUtil.safeSleep(AudioSocketProtocol.FRAME_MS);
        }
    }

    /* ==================== 收听端：通道音频分发 ==================== */

    private void onAudio(byte[] pcm) {
        for (Consumer<byte[]> listener : rawAudioListeners) {
            try {
                listener.accept(pcm);
            } catch (Exception e) {
                log.warn("裸音频监听器处理异常[通道={}]==>>{}", uniqueId, e.getMessage());
            }
        }
    }

    /**
     * 挂载裸音频监听器（支持多个并存）
     *
     * @param listener 监听器，接收 8kHz 16位线性 PCM 帧
     */
    public void addRawAudioListener(Consumer<byte[]> listener) {
        if (listener != null) {
            rawAudioListeners.add(listener);
        }
    }

    /**
     * 移除裸音频监听器
     *
     * @param listener 要移除的监听器
     */
    public void removeRawAudioListener(Consumer<byte[]> listener) {
        rawAudioListeners.remove(listener);
    }

    /**
     * 开始捕获通道音频并写入指定流（录音/转存等场景的便捷方法）
     *
     * @param out     目标输出流（如文件流），由调用方提供
     * @param wrapWav true=封装 WAV 头（可直接作为 WAV 文件）；false=裸 PCM
     * @return 关闭句柄，关闭时停止捕获并关闭目标流
     */
    public AutoCloseable capture(OutputStream out, boolean wrapWav) {
        if (wrapWav) {
            try {
                new WavStreamWriter(out, AudioSocketProtocol.SAMPLE_RATE, 1, 16);
            } catch (IOException e) {
                throw new IllegalStateException("写入 WAV 头失败", e);
            }
        }
        AtomicReference<Consumer<byte[]>> ref = new AtomicReference<>();
        Consumer<byte[]> listener = pcm -> {
            try {
                synchronized (out) {
                    out.write(pcm);
                    out.flush();
                }
            } catch (IOException e) {
                log.warn("音频捕获写入失败[通道={}]==>>{}", uniqueId, e.getMessage());
                removeRawAudioListener(ref.get());
            }
        };
        ref.set(listener);
        addRawAudioListener(listener);
        return () -> {
            removeRawAudioListener(listener);
            IoUtil.close(out);
        };
    }

    /* ==================== 推送端：PCM 流 → 通道 ==================== */

    /**
     * 将 PCM 音频流实时推送到通道（阻塞方法，直到流读完、被打断或连接关闭）
     * <br />
     * 同一会话内串行播放：若已有播放正在进行，会先打断旧的再播新的。
     * 音频源（如 TTS 合成）应由调用方通过有界管道与本方法衔接，以获得背压控制。
     *
     * @param pcmInput       PCM 音频输入流，读完（EOF）即播放结束
     * @param sourceSampleRate 源音频采样率（Hz）
     */
    public synchronized void pump(InputStream pcmInput, int sourceSampleRate) {
        if (isClosed()) {
            return;
        }
        stopPlay();
        AtomicBoolean stopFlag = new AtomicBoolean(false);
        playStopFlag = stopFlag;
        try {
            pumpToChannel(pcmInput, sourceSampleRate, stopFlag);
        } finally {
            if (playStopFlag == stopFlag) {
                playStopFlag = null;
            }
        }
    }

    /**
     * 创建裸音频播放器（异步队列式，默认缓冲上限 {@value MediaStreamPlayer#DEFAULT_MAX_BUFFER_MS}ms）
     * <br />
     * 用于外部音频源通过 {@link MediaStreamPlayer#write(byte[])} 非阻塞写入任意采样率的 PCM，
     * 框架负责重采样、分帧与实时节奏控制。
     *
     * @param sourceSampleRate 源音频采样率（如大模型输出的 24000）
     * @return 播放器，会话关闭时自动停止
     */
    public MediaStreamPlayer createPlayer(int sourceSampleRate) {
        return createPlayer(sourceSampleRate, MediaStreamPlayer.DEFAULT_MAX_BUFFER_MS);
    }

    /**
     * 创建裸音频播放器（异步队列式）
     *
     * @param sourceSampleRate 源音频采样率
     * @param maxBufferMs      缓冲上限（毫秒），溢出时丢弃最旧数据
     * @return 播放器，会话关闭时自动停止
     */
    public MediaStreamPlayer createPlayer(int sourceSampleRate, int maxBufferMs) {
        MediaStreamPlayer player = new MediaStreamPlayer(connection, uniqueId, sourceSampleRate, maxBufferMs);
        players.add(player);
        player.start();
        return player;
    }

    /**
     * 从 PCM 输入流读取 → 重采样 → 20ms 分帧 → 按实时节奏发送到通道
     */
    private void pumpToChannel(InputStream pcmInput, int sampleRate, AtomicBoolean stopFlag) {
        PcmResampler resampler = new PcmResampler(sampleRate, AudioSocketProtocol.SAMPLE_RATE);
        byte[] readBuf = new byte[4096];
        byte[] acc = new byte[AudioSocketProtocol.FRAME_BYTES];
        int accLen = 0;
        long nextSendTime = System.currentTimeMillis();
        try {
            int len;
            while ((len = pcmInput.read(readBuf)) != -1) {
                byte[] pcm = resampler.process(readBuf, 0, len);
                int off = 0;
                while (off < pcm.length) {
                    if (stopFlag.get() || connection.isClosed()) {
                        drain(pcmInput);
                        return;
                    }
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
            // 尾部不足一帧：补静音后发送，保证语音完整
            if (accLen > 0 && !stopFlag.get() && !connection.isClosed()) {
                Arrays.fill(acc, accLen, AudioSocketProtocol.FRAME_BYTES, (byte) 0);
                connection.sendAudio(acc, 0, AudioSocketProtocol.FRAME_BYTES);
            }
        } catch (IOException e) {
            log.warn("实时流播放 IO 异常[通道={}]==>>{}", uniqueId, e.getMessage());
        }
    }

    /**
     * 实时节奏控制：每 20ms 发送一帧，避免 Asterisk 收到突发数据后快放
     *
     * @param nextSendTime 本帧的计划发送时间
     * @return 下一帧的计划发送时间
     */
    private long pace(long nextSendTime) {
        long sleep = nextSendTime - System.currentTimeMillis();
        if (sleep > 0) {
            ThreadUtil.safeSleep(sleep);
        }
        // 严重滞后（如 GC、网络抖动）时对齐当前时间，避免积压后的追赶播放
        if (System.currentTimeMillis() - nextSendTime > 1000) {
            return System.currentTimeMillis() + AudioSocketProtocol.FRAME_MS;
        }
        return nextSendTime + AudioSocketProtocol.FRAME_MS;
    }

    /**
     * 打断或连接关闭后，静默排空输入流，
     * 让音频源线程能正常写完并退出，避免管道写满导致其阻塞或抛出 Broken pipe
     */
    private void drain(InputStream in) {
        byte[] buf = new byte[4096];
        try {
            // 连接已关闭时无需再排空，立即退出释放播放线程
            while (!connection.isClosed() && in.read(buf) != -1) {
                // 丢弃数据
            }
        } catch (IOException ignored) {
            // 管道断开即结束
        }
    }

    /**
     * 打断当前播放（用户说话抢话时调用）
     */
    public void stopPlay() {
        AtomicBoolean flag = playStopFlag;
        if (flag != null) {
            flag.set(true);
        }
    }

    /**
     * 是否正在播放
     */
    public boolean isPlaying() {
        return playStopFlag != null;
    }

    /* ==================== DTMF ==================== */

    /**
     * 设置 DTMF 按键监听器（收号使用）
     */
    public void setDtmfListener(Consumer<Character> listener) {
        connection.setDtmfListener(listener);
    }

    /* ==================== 生命周期 ==================== */

    private void onConnectionClosed() {
        close(false);
    }

    public boolean isClosed() {
        return closed.get() || connection.isClosed();
    }

    @Override
    public void close() {
        close(true);
    }

    private void close(boolean sendTerminate) {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        stopPlay();
        // 释放所有裸音频播放器与监听器
        players.forEach(MediaStreamPlayer::stop);
        players.clear();
        rawAudioListeners.clear();
        if (sendTerminate) {
            connection.sendTerminate();
        }
        connection.close();
        log.info("实时媒体流会话已关闭[通道={}]", uniqueId);
    }

}
