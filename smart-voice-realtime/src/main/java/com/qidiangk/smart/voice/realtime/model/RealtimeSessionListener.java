package com.qidiangk.smart.voice.realtime.model;

import com.qidiangk.smart.voice.realtime.function.FunctionCallRequest;

/**
 * 端对端实时对话统一事件监听，各厂商适配器负责转换私有协议事件为本接口回调。
 *
 * @author mr.g
 */
public interface RealtimeSessionListener {

	/** 服务端 VAD 检测到用户开始说话（模型播放中即为打断触发点） */
	default void onUserSpeechStarted() {}

	/** 服务端 VAD 检测到用户说话结束 */
	default void onUserSpeechStopped() {}

	/** 用户一句话的最终识别文本 */
	default void onUserTranscript(String transcript) {}

	/**
	 * 用户最终发言（携控制面关联标识）：customize 经此上送 reqId／utteranceId，供 owner 回显 turn.decision。
	 * <br/>
	 * 默认退化为 {@link #onUserTranscript(String)}（丢弃关联标识），端对端厂商无需感知。
	 *
	 * @param reqId       Python 分配的请求标识
	 * @param utteranceId Python 分配的发言标识
	 * @param transcript  最终识别文本
	 */
	default void onUserFinal(String reqId, String utteranceId, String transcript) {
		onUserTranscript(transcript);
	}

	/** 模型开始新一轮响应（可据此重置打断状态） */
	default void onResponseCreated() {}

	/** 本地适配器可声明这轮来自主动播报。 */
	default void onResponseCreated(boolean system) {
		onResponseCreated(null, null, null, system);
	}

	/**
	 * 模型开始新一轮响应（携控制面关联标识）：customize 经此上送 reqId／responseId／utteranceId／system，
	 * 供 owner 分配 turnSeq、执行 beforeTurn 并回显 response.accepted。
	 * <br/>
	 * 默认退化为 {@link #onResponseCreated()}，端对端厂商无需感知。
	 *
	 * @param reqId       关联请求标识（系统播报可为空）
	 * @param responseId  响应标识
	 * @param utteranceId 关联发言标识（可空）
	 * @param system      是否系统播报轮次（开场语／技能播报等，跳过普通 beforeTurn／afterTurn）
	 */
	default void onResponseCreated(String reqId, String responseId, String utteranceId, boolean system) {
		onResponseCreated();
	}

	/**
	 * 服务端确认会话配置生效
	 *
	 * @param outputSampleRate 服务端实际生效的输出音频采样率，无法解析时为 null
	 */
	default void onSessionConfigured(Integer outputSampleRate) {}

	/** 模型响应音频流（PCM 原始数据） */
	default void onBotAudio(byte[] pcm) {}

	/** 模型本轮响应音频生成完毕 */
	default void onBotAudioDone() {}

	default void onBotAudioDone(String responseId) {
		onBotAudioDone();
	}

	/** 模型候选转写增量（累计文本契约）；未实现的厂商沿用完整转写路径，不产生额外调用。 */
	default void onBotTranscriptDelta(String cumulativeText) {}

	/** 模型本轮响应的完整文本 */
	default void onBotTranscript(String transcript) {}

	default void onBotTranscript(String responseId, String transcript) {
		onBotTranscript(transcript);
	}

	/**
	 * 本轮响应结束（含被用户打断而取消的情况）
	 *
	 * @param truncated 服务端是否判定本轮非正常完成（response.status 非 completed）：
	 *                  被 VAD/主动取消打断、触顶截断或出错时为 true，正常播完为 false。
	 *                  适配器无法解析该状态时应传 false，退化为"未截断"的安全默认。
	 */
	default void onResponseDone(boolean truncated) {}

	default void onResponseDone(String responseId, boolean truncated) {
		onResponseDone(truncated);
	}

	/**
	 * 模型请求调用工具（Function Calling）
	 * <br/>
	 * 会话内部路由到业务侧 {@code FunctionCallHandler} 执行，
	 * 结果经 {@code RealtimeModelSession#submitFunctionResult} 回传模型
	 */
	default void onFunctionCall(FunctionCallRequest request) {}

	/** 对话出错 */
	default void onError(String message) {}

	/** 厂商确认当前连接不可继续使用，但可新建模型会话。 */
	default void onReconnectRequired(String reason) {
		onError(reason);
	}

	/** Run after events sent before this callback have been handled by the call owner. */
	default void afterDispatch(Runnable action) {
		action.run();
	}

	default void onUserSpeechStarted(long audioStartMs) {
		onUserSpeechStarted();
	}

	/** 用户 DTMF 按键（customize 经 Python {@code media.dtmf} 上行；端对端厂商由媒体管线直接投递会话） */
	default void onDtmf(char digit) {}

	/** 连接关闭 */
	default void onClosed(int code, String reason) {}
}
