package com.qidiangk.smart.voice.realtime.record;

/** 记录实现由宿主提供；调用方不得将未知的播放进度当作用户已听完。 */
@FunctionalInterface
public interface RealtimeCallRecorder {
    void record(TurnRecord record);

    /** PCM 为 s16le 单声道，数组在入口和出口均复制，记录载荷不可变。 */
    record TurnRecord(String sessionId, long generation, long utteranceId, long turnSeq,
                      Role role, String text, byte[] pcm, int sampleRate,
                      boolean truncated, boolean incomplete, Playback playback) {
        public TurnRecord {
            if (sampleRate <= 0) { throw new IllegalArgumentException("采样率必须为正数"); }
            pcm = pcm == null ? null : pcm.clone();
        }
        @Override public byte[] pcm() { return pcm == null ? null : pcm.clone(); }
    }
    enum Role { USER, ASSISTANT }
    enum Playback { UNKNOWN, OUTPUT_FINISHED, INTERRUPTED }
}
