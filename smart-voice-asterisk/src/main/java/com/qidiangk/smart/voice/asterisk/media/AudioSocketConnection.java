package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.thread.ThreadUtil;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * AudioSocket 连接
 * <br />
 * 封装一条与 Asterisk 通道对应的 TCP 连接，负责：
 * <ul>
 *   <li>接收方向：解析协议帧，将通道音频（统一转为 8kHz 16位线性 PCM）与 DTMF 分发给监听器</li>
 *   <li>发送方向：将 8kHz 16位线性 PCM 封装为协议帧写入通道（调用方负责实时节奏控制）</li>
 * </ul>
 *
 * @author mr.g
 */
@Slf4j
public class AudioSocketConnection implements AutoCloseable {

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    @Getter
    private final String uuid;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /** 音频监听器：8kHz 16位线性 PCM 数据块 */
    private volatile Consumer<byte[]> audioListener;
    /** DTMF 监听器 */
    private volatile Consumer<Character> dtmfListener;
    /** 最近一次成功发送音频的时间戳 */
    private volatile long lastSendAt;
    /** 连接关闭回调（对端关闭、挂断或主动关闭时触发，仅触发一次） */
    private volatile Runnable closeListener;

    /** 非 8kHz 音频的重采样器缓存 */
    private final Map<Byte, PcmResampler> resamplers = new ConcurrentHashMap<>();

    /**
     * @param socket 已建立且完成握手读取的 TCP 连接
     * @param uuid   握手消息中的 UUID（与 AGI 执行 AudioSocket 应用时传入的 UUID 一致）
     * @param in     已存在的输入流（服务端读取握手时可能已带缓冲，必须复用）
     */
    public AudioSocketConnection(Socket socket, String uuid, DataInputStream in) throws IOException {
        this.socket = socket;
        this.uuid = uuid;
        this.in = in;
        this.out = socket.getOutputStream();
    }

    public void setAudioListener(Consumer<byte[]> audioListener) {
        this.audioListener = audioListener;
    }

    public void setDtmfListener(Consumer<Character> dtmfListener) {
        this.dtmfListener = dtmfListener;
    }

    public void setCloseListener(Runnable closeListener) {
        this.closeListener = closeListener;
    }

    /**
     * 启动接收线程，持续解析对端发来的协议帧
     */
    public void startReader() {
        ThreadUtil.execute(this::readLoop);
    }

    private void readLoop() {
        try {
            while (!closed.get()) {
                int kind = in.read();
                if (kind == -1) {
                    break;
                }
                int len = in.readUnsignedShort();
                byte[] payload = new byte[len];
                in.readFully(payload);
                handle((byte) kind, payload);
            }
        } catch (EOFException | SocketException e) {
            // 对端断开（通常是电话挂断），无需告警
            log.debug("AudioSocket 连接断开[uuid={}]==>>{}", uuid, e.getMessage());
        } catch (IOException e) {
            if (!closed.get()) {
                log.warn("AudioSocket 读取异常[uuid={}]==>>{}", uuid, e.getMessage());
            }
        } finally {
            close();
        }
    }

    private void handle(byte kind, byte[] payload) {
        if (AudioSocketProtocol.isAudioKind(kind)) {
            Consumer<byte[]> listener = audioListener;
            if (listener == null) {
                return;
            }
            byte[] pcm = payload;
            int rate = AudioSocketProtocol.sampleRateOf(kind);
            if (rate != AudioSocketProtocol.SAMPLE_RATE) {
                pcm = resamplers.computeIfAbsent(kind, k -> new PcmResampler(rate, AudioSocketProtocol.SAMPLE_RATE)).process(payload, 0, payload.length);
            }
            listener.accept(pcm);
        } else if (kind == AudioSocketProtocol.KIND_DTMF) {
            Consumer<Character> listener = dtmfListener;
            if (listener != null && payload.length > 0) {
                listener.accept((char) payload[0]);
            }
        } else if (kind == AudioSocketProtocol.KIND_TERMINATE || kind == AudioSocketProtocol.KIND_ERROR) {
            if (kind == AudioSocketProtocol.KIND_ERROR && payload.length > 0) {
                log.warn("AudioSocket 对端返回错误[uuid={}, code={}]", uuid, payload[0]);
            }
            close();
        }
    }

    /**
     * 发送音频到通道
     * <br />
     * 数据必须为 8kHz 16位线性单声道 PCM；调用方需自行控制发送节奏（每 20ms 一帧），
     * 否则 Asterisk 会按到达顺序立即排队播放，导致语速异常。
     *
     * @param pcm PCM 数据
     * @param off 偏移
     * @param len 长度
     */
    public synchronized void sendAudio(byte[] pcm, int off, int len) throws IOException {
        if (closed.get()) {
            throw new IOException("AudioSocket 连接已关闭");
        }
        // 帧头与 PCM 必须一起交给 Socket，避免 TCP_NODELAY 下帧头先到、
        // 写线程被调度挂起时触发 Asterisk 对帧体仅 5ms 的等待超时。
        byte[] header = AudioSocketProtocol.header(AudioSocketProtocol.KIND_AUDIO_8K, len);
        byte[] frame = Arrays.copyOf(header, header.length + len);
        System.arraycopy(pcm, off, frame, header.length, len);
        out.write(frame);
        out.flush();
        lastSendAt = System.currentTimeMillis();
    }

    /** 最近一次成功发送音频的时间戳（会话级空闲保活据此补静音帧） */
    public long lastSendAt() {
        return lastSendAt;
    }

    /**
     * 发送终止消息，让 AudioSocket 应用正常退出（不发送时直接关闭连接同样有效）
     */
    public synchronized void sendTerminate() {
        if (closed.get()) {
            return;
        }
        try {
            out.write(AudioSocketProtocol.header(AudioSocketProtocol.KIND_TERMINATE, 0));
            out.flush();
        } catch (IOException e) {
            log.debug("发送终止消息失败[uuid={}]==>>{}", uuid, e.getMessage());
        }
    }

    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            IoUtil.close(socket);
            Runnable listener = closeListener;
            if (listener != null) {
                try {
                    listener.run();
                } catch (Exception e) {
                    log.warn("AudioSocket 关闭回调异常[uuid={}]==>>{}", uuid, e.getMessage());
                }
            }
        }
    }

}
