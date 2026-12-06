package com.qidiangk.smart.voice.realtime.model;

import java.util.concurrent.CompletionStage;

/** Transport operations used by the local speaker gate. */
public interface GatedRealtimeModel extends RealtimeModelSession {
    boolean supportsSpeakerGate();
    void setSpeakerGateEnabled(boolean enabled);
    boolean hasPendingGeneration();
    long responseToken();
    CompletionStage<Boolean> cancelForSpeakerGate(long token);
    String speechItemAt(long audioMs);
    CompletionStage<Boolean> isolateInput(String itemId);
	/** 透明门控模式下可选的交界段隔离能力。 */
	default boolean supportsTransparentInputIsolation() { return false; }
    boolean needsIsolationSilence();

    int serverSilenceMs();
    boolean sendAudioFrame(byte[] pcm);
    long queuedAudioBytes();
    void abortTransport();
}
