package com.qidiangk.smart.voice.asterisk.audio;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * WAV 流式写入器
 * <br/>
 * 先写入占位 WAV 头（data size = 0x7FFFFFFF），随后流式追加 PCM 数据，
 * 读取方（如 ASR 引擎）读到 EOF 为止，无需回写真实长度。
 * <br/>
 * 用于实时流模式下把通道音频以 WAV 格式（与 MixMonitor 录音文件一致）
 * 通过管道流持续投喂给 ASR 引擎，保证现有 AsrClient 实现零改动。
 *
 * @author mr.g
 */
public class WavStreamWriter implements AutoCloseable {

    /** 流式场景使用的最大数据长度，读取方读到 EOF 为止 */
    private static final int MAX_DATA_SIZE = 0x7FFFFFFF;

    private final OutputStream out;
    private volatile boolean closed = false;

    public WavStreamWriter(OutputStream out, int sampleRate, int numChannels, int bitsPerSample) throws IOException {
        this.out = out;
        writeWavHeader(sampleRate, numChannels, bitsPerSample);
    }

    /**
     * 写入 WAV 文件头（44字节）
     */
    private void writeWavHeader(int sampleRate, int numChannels, int bitsPerSample) throws IOException {
        int byteRate = sampleRate * numChannels * bitsPerSample / 8;
        short blockAlign = (short) (numChannels * bitsPerSample / 8);

        ByteBuffer bb = ByteBuffer.allocate(44);
        bb.order(ByteOrder.LITTLE_ENDIAN);

        // RIFF chunk descriptor
        bb.put("RIFF".getBytes());
        bb.putInt(36 + MAX_DATA_SIZE);
        bb.put("WAVE".getBytes());

        // fmt sub-chunk
        bb.put("fmt ".getBytes());
        bb.putInt(16);
        bb.putShort((short) 1);         // PCM
        bb.putShort((short) numChannels);
        bb.putInt(sampleRate);
        bb.putInt(byteRate);
        bb.putShort(blockAlign);
        bb.putShort((short) bitsPerSample);

        // data sub-chunk
        bb.put("data".getBytes());
        bb.putInt(MAX_DATA_SIZE);

        out.write(bb.array());
        out.flush();
    }

    /**
     * 追加 PCM 音频数据
     */
    public synchronized void write(byte[] audioData) throws IOException {
        if (closed) {
            throw new IOException("WavStreamWriter already closed");
        }
        out.write(audioData);
        out.flush();
    }

    /**
     * 追加 PCM 音频数据（带偏移和长度）
     */
    public synchronized void write(byte[] audioData, int off, int len) throws IOException {
        if (closed) {
            throw new IOException("WavStreamWriter already closed");
        }
        out.write(audioData, off, len);
        out.flush();
    }

    /**
     * 关闭写入端（向读取端发送 EOF）
     */
    @Override
    public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            out.flush();
            out.close();
        }
    }

}
