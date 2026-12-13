package com.qidiangk.smart.voice.realtime.media;

import com.qidiangk.smart.voice.realtime.RealtimeCallSession;
import com.qidiangk.smart.voice.realtime.SessionSignal;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** 媒体策略边界：阻塞电话应用与信号等待由策略选择，绝不并发占用 AGI。 */
public interface RealtimeMedia extends AutoCloseable {
	void prepare(AgiSupport support);

	SessionSignal awaitSignal(RealtimeCallSession session, long timeout, TimeUnit unit) throws InterruptedException;

	void resume(AgiSupport support);

	void suspend();

	void startPlayback(String channelName);

	void attachUserAudio(Consumer<byte[]> listener);

	void detachUserAudio();

	/** 挂载 DTMF 按键监听（收号用），媒体流会话重建后自动重挂；customize 音频不经 JVM 为 no-op */
	void attachDtmf(Consumer<Character> listener);

	/** 摘除 DTMF 按键监听 */
	void detachDtmf();

	void feedBotAudio(byte[] pcm);

	void archiveBotAudio(byte[] pcm);

	byte[] drainBotAudio();

	void archiveUserAudio(byte[] pcm);

	byte[] drainUserAudio();

	boolean isPlaying();

	boolean isBotAudioPlaying();

	void interrupt();

	void stopPlayback();

	long getPlayedBytes();

	long getDroppedBytes();

	long getDroppedFrames();

	boolean isSessionClosed();

	boolean isUserArchiveIncomplete();

	boolean isBotArchiveIncomplete();

	@Override
	void close();
}
