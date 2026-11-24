package com.qidiangk.smart.voice.asterisk.media;

import java.io.ByteArrayOutputStream;

/**
 * PCM 线性插值重采样器
 * <br/>
 * 针对单声道 16 位小端线性 PCM 的流式重采样（如 TTS 输出的 16kHz/24kHz → AudioSocket 的 8kHz），
 * 有状态：跨数据块保持分数位置与上一采样，保证块边界处的插值连续性。
 * <br/>
 * 非线程安全，单个会话内应由单一线程使用。
 *
 * @author mr.g
 */
public class PcmResampler {

    private final int fromRate;
    private final int toRate;
    private final boolean passthrough;
    private final double step;

    /** 当前读取位置（以输入采样为单位，相对当前数据块） */
    private double position = 0;
    /** 上一数据块的最后一个采样，用于跨块插值 */
    private int carrySample = 0;
    private boolean hasCarry = false;

    public PcmResampler(int fromRate, int toRate) {
        this.fromRate = fromRate;
        this.toRate = toRate;
        this.passthrough = fromRate == toRate;
        this.step = (double) fromRate / toRate;
    }

    /**
     * 重采样一个数据块
     *
     * @param in  输入 PCM（16位小端单声道）
     * @param off 偏移
     * @param len 长度（字节数，必须为偶数）
     * @return 重采样后的 PCM 字节
     */
    public byte[] process(byte[] in, int off, int len) {
        if (passthrough) {
            byte[] out = new byte[len];
            System.arraycopy(in, off, out, 0, len);
            return out;
        }

        int inSamples = len / 2;
        if (inSamples <= 0) {
            return new byte[0];
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream((int) (inSamples / step) * 2 + 4);
        while (position < inSamples) {
            int idx = (int) position;
            double frac = position - idx;

            int cur = readSample(in, off + idx * 2);
            int next = (idx + 1 < inSamples) ? readSample(in, off + (idx + 1) * 2) : cur;
            int value;
            if (idx == 0 && hasCarry && frac > 0) {
                // 跨块边界：用上一块的尾采样做插值，保证连续性
                value = (int) (carrySample + (cur - carrySample) * frac);
            } else {
                value = (int) (cur + (next - cur) * frac);
            }

            out.write(value & 0xFF);
            out.write((value >> 8) & 0xFF);
            position += step;
        }

        position -= inSamples;
        carrySample = readSample(in, off + (inSamples - 1) * 2);
        hasCarry = true;
        return out.toByteArray();
    }

    /**
     * 重置状态（开始新一轮音频输出前调用）
     */
    public void reset() {
        position = 0;
        carrySample = 0;
        hasCarry = false;
    }

    private static int readSample(byte[] buf, int index) {
        return (short) ((buf[index] & 0xFF) | (buf[index + 1] << 8));
    }

}
