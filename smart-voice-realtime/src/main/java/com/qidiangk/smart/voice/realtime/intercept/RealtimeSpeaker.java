package com.qidiangk.smart.voice.realtime.intercept;

/**
 * 会话播报句柄，拦截器认领关键字拦截后通过本句柄驱动后续播报。
 *
 * @author mr.g
 */
public interface RealtimeSpeaker {

	/** 固定文本播报，模型将原文一字不差朗读出来 */
	void speak(String text);

	/** 指令驱动播报，模型结合指令与对话上下文自由组织语言生成应答 */
	void instruct(String instruction, String fallbackText);

	/** 请求音频保持，异步判定期间暂停投喂模型音频，超时后自动释放 */
	default void requestAudioHold(long timeoutMs) {}

	/**
	 * 预置音频保持：转写到达前先为当前这句的回答扣留一小段，转写到达后由正式判定接管这个窗口。
	 * 与 {@link #requestAudioHold(long)} 的区别是最终转写不会把它当作上一轮的保持而丢弃。旧实现默认等同普通保持。
	 */
	default void prearmAudioHold(long timeoutMs) {
		requestAudioHold(timeoutMs);
	}

	/**
	 * 释放此前由 requestAudioHold 扣留的候选音频。
	 * 仅供安全门控调用；discard=true 丢弃，false 放行。旧实现为空操作时保持原行为。
	 */
	default void releaseAudioHold(boolean discard) {}

	/** 队列化固定文本播报，等待当前模型音频播完后再执行 */
	default void speakQueued(String text) {
		speak(text);
	}

	/** 队列化指令驱动播报，等待当前模型音频播完后再执行 */
	default void instructQueued(String instruction, String fallbackText) {
		instruct(instruction, fallbackText);
	}

	/**
	 * 缓存音频播报（<b>系统替换</b>语义）：直接播放预合成的 24kHz／16bit／单声道 s16le PCM，不经模型朗读。
	 * <p>
	 * 与 {@link #speak(String)} 同属系统替换：会话先丢弃音频保持缓冲、取消在途候选并作废尚未到达的候选响应，
	 * 再以<b>独立 playbackId</b>（不占用候选 responseSeq）按 20ms 分块投喂媒体管道；缓存播放与候选的留痕标签可区分。
	 * 新用户发言／新转写／打断／重连／关闭均使本段播放停止且旧 done 失效。
	 * <p>
	 * 会话按 {@code adapter.getOutputSampleRate(config)} <b>严格守卫</b>：输出采样率非 24kHz 时退化为
	 * {@link #speak(String)}。默认实现即退化为 {@code speak(text)}，旧实现零行为变化。
	 *
	 * @param pcm24kMono16 预合成 PCM（24kHz、16 位、单声道、小端）；调用后数组可复用，会话自行复制
	 * @param text         对应文本（采样率守卫退化朗读与留痕用）
	 * @param label        留痕标签（区分缓存播放与候选，可为空）
	 */
	default void speakCachedPcm(byte[] pcm24kMono16, String text, String label) {
		speak(text);
	}

	/**
	 * 缓冲音频播报（<b>保留候选</b>语义）：播放缓冲话术期间保留候选音频保持，不取消模型响应，
	 * 不改变候选的 responseSeq／botText；候选仍在保持窗口内等待门控裁决。
	 * <p>
	 * 采样率守卫、20ms 分块投喂、独立 playbackId、停止条件与完成估算限制同 {@link #speakCachedPcm}。
	 * 采样率守卫命中时退化为 {@link #speak(String)}（系统替换语义），缓冲语义随之失效。
	 *
	 * @param pcm24kMono16 预合成 PCM（24kHz、16 位、单声道、小端）；调用后数组可复用，会话自行复制
	 * @param text         对应文本（采样率守卫退化朗读与留痕用）
	 * @param label        留痕标签（区分缓冲播放与候选，可为空）
	 */
	default void speakBufferPcm(byte[] pcm24kMono16, String text, String label) {
		speak(text);
	}
}
