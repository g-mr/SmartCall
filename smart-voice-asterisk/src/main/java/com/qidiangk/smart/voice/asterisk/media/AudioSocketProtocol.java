package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.util.StrUtil;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * AudioSocket 协议定义
 * <br />
 * Asterisk 官方的 TCP 实时音频流协议（app_audiosocket / res_audiosocket，Asterisk 18+）。
 * 每个消息由 3 字节头（1 字节类型 + 2 字节大端长度）和变长负载组成。
 *
 * @see <a href="https://docs.asterisk.org/Configuration/Channel-Drivers/AudioSocket/">Asterisk AudioSocket 官方文档</a>
 * @author mr.g
 */
public final class AudioSocketProtocol {

    /** 终止连接（关闭 Socket 同样有效） */
    public static final byte KIND_TERMINATE = 0x00;
    /** 握手消息，负载为音频流的 UUID（16 字节二进制） */
    public static final byte KIND_UUID = 0x01;
    /** DTMF 按键，负载为 1 字节 ASCII */
    public static final byte KIND_DTMF = 0x03;
    /** 音频负载：16位有符号线性 PCM，8kHz，单声道，小端 */
    public static final byte KIND_AUDIO_8K = 0x10;
    /** 音频负载：16位有符号线性 PCM，12kHz，单声道，小端 */
    public static final byte KIND_AUDIO_12K = 0x11;
    /** 音频负载：16位有符号线性 PCM，16kHz，单声道，小端 */
    public static final byte KIND_AUDIO_16K = 0x12;
    /** 音频负载：16位有符号线性 PCM，24kHz，单声道，小端 */
    public static final byte KIND_AUDIO_24K = 0x13;
    /** 音频负载：16位有符号线性 PCM，32kHz，单声道，小端 */
    public static final byte KIND_AUDIO_32K = 0x14;
    /** 音频负载：16位有符号线性 PCM，44.1kHz，单声道，小端 */
    public static final byte KIND_AUDIO_44K = 0x15;
    /** 音频负载：16位有符号线性 PCM，48kHz，单声道，小端 */
    public static final byte KIND_AUDIO_48K = 0x16;
    /** 音频负载：16位有符号线性 PCM，96kHz，单声道，小端 */
    public static final byte KIND_AUDIO_96K = 0x17;
    /** 音频负载：16位有符号线性 PCM，192kHz，单声道，小端 */
    public static final byte KIND_AUDIO_192K = 0x18;
    /** 错误消息，负载为可选的应用级错误码（0x01=对端挂断 0x02=转发失败 0x04=内存错误） */
    public static final byte KIND_ERROR = (byte) 0xFF;

    /** AudioSocket dialplan 应用的固定传输采样率 */
    public static final int SAMPLE_RATE = 8000;
    /** 发送帧长（毫秒），与电话语音帧习惯保持一致 */
    public static final int FRAME_MS = 20;
    /** 一帧包含的采样数（8kHz * 20ms） */
    public static final int FRAME_SAMPLES = SAMPLE_RATE * FRAME_MS / 1000;
    /** 一帧的字节数（16位线性 PCM，每采样2字节） */
    public static final int FRAME_BYTES = FRAME_SAMPLES * 2;

    private AudioSocketProtocol() {
    }

    /**
     * 构建 3 字节消息头
     *
     * @param kind       消息类型
     * @param payloadLen 负载长度（大端 16 位）
     */
    public static byte[] header(byte kind, int payloadLen) {
        return new byte[]{
                kind,
                (byte) ((payloadLen >>> 8) & 0xFF),
                (byte) (payloadLen & 0xFF)
        };
    }

    /**
     * 是否为音频消息类型
     */
    public static boolean isAudioKind(byte kind) {
        return kind >= KIND_AUDIO_8K && kind <= KIND_AUDIO_192K;
    }

    /**
     * 音频消息类型对应的采样率
     */
    public static int sampleRateOf(byte kind) {
        switch (kind) {
            case KIND_AUDIO_12K:
                return 12000;
            case KIND_AUDIO_16K:
                return 16000;
            case KIND_AUDIO_24K:
                return 24000;
            case KIND_AUDIO_32K:
                return 32000;
            case KIND_AUDIO_44K:
                return 44100;
            case KIND_AUDIO_48K:
                return 48000;
            case KIND_AUDIO_96K:
                return 96000;
            case KIND_AUDIO_192K:
                return 192000;
            default:
                return SAMPLE_RATE;
        }
    }

    /**
     * 解析握手消息中的 UUID
     * <br />
     * 标准负载为 16 字节二进制 UUID；同时兼容按 ASCII 字符串携带 UUID 的实现。
     *
     * @param payload 握手消息负载
     * @return 标准格式的 UUID 字符串
     */
    public static String parseUuid(byte[] payload) {
        if (payload.length == 16) {
            ByteBuffer bb = ByteBuffer.wrap(payload);
            return new UUID(bb.getLong(), bb.getLong()).toString();
        }
        return StrUtil.trim(new String(payload, StandardCharsets.UTF_8));
    }

}
