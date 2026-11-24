package com.qidiangk.smart.voice.realtime.media;

import java.io.ByteArrayOutputStream;

/** 留档达到上限后保留已有前缀并标记缺口；不影响实时播放。 */
public final class AudioArchiveBuffer {
    private final int maxBytes;
    private ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private boolean incomplete;
    private boolean drainedIncomplete;

    public AudioArchiveBuffer(int maxBytes) {
        if (maxBytes <= 0 || maxBytes % 2 != 0) { throw new IllegalArgumentException("PCM 容量必须为正偶数"); }
        this.maxBytes = maxBytes;
    }

    public synchronized void append(byte[] pcm) {
        if (pcm == null || pcm.length == 0 || incomplete) { return; }
        int count = Math.min(pcm.length, maxBytes - buffer.size()) & ~1;
        buffer.write(pcm, 0, count);
        incomplete = count != pcm.length;
    }

    public synchronized byte[] drain() {
        byte[] pcm = buffer.toByteArray();
        drainedIncomplete = incomplete;
        buffer = new ByteArrayOutputStream();
        incomplete = false;
        return pcm;
    }

    /** 最近一次 drain 的完整性，与该次返回数据对应。 */
    public synchronized boolean drainedIncomplete() { return drainedIncomplete; }

    public synchronized void clear() {
        buffer = new ByteArrayOutputStream();
        incomplete = false;
        drainedIncomplete = false;
    }
}
