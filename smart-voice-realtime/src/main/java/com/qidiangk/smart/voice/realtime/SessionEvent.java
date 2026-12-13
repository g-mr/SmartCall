package com.qidiangk.smart.voice.realtime;

import com.qidiangk.smart.voice.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.voice.realtime.transfer.TransferOutcome;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;

/**
 * 会话控制事件（全部投递到会话的<b>单线程控制事件循环</b>串行处理）
 * <br/>
 * 并发模型不变量：无论事件来自 WebSocket 回调、静默巡检、技能异步还是 AGI 线程，一律只投递到控制队列，
 * 由会话独占的控制线程按 FIFO 逐件处理。因此所有会话状态（打断标志、响应生成中、轮次留档等）只在
 * 这根线程上读写，退化为普通字段（无需 volatile/Atomic）；唯一例外是高频用户上行 PCM 走独立媒体线程，
 * 且该路径只读状态、不写状态。
 *
 * @author mr.g
 */
public interface SessionEvent {

	/** 会话启动：触发拦截器 onSessionStart、启动巡检心跳 */
	record SessionStart() implements SessionEvent {
	}

	/** 开场仲裁到点（延迟一拍触发）：用户未先开口则播报开场语 */
	record GreetingCheck() implements SessionEvent {
	}

	/** 服务端 VAD 检测到用户开始说话（打断触发点） */
	record UserSpeechStarted(long audioStartMs) implements SessionEvent {
		public UserSpeechStarted() {
			this(-1);
		}
	}

	/** 服务端 VAD 检测到用户说话结束 */
	record UserSpeechStopped() implements SessionEvent {
	}

	/** 用户 DTMF 按键（customize 经 Python media.dtmf 上行；端对端厂商由媒体管线直接投递收号队列） */
	record Dtmf(char digit) implements SessionEvent {
	}

	/** 用户一句话最终识别文本 */
	record UserTranscript(String text) implements SessionEvent {
	}

	/**
	 * 用户最终发言（customize 控制面：携 reqId／utteranceId 关联标识，供 owner 回显 turn.decision）
	 * <br/>
	 * 端对端厂商走 {@link UserTranscript}（无关联标识）；customize 走本事件。二者共用同一拦截链。
	 */
	record UserFinal(String reqId, String utteranceId, String text) implements SessionEvent {
	}

	/**
	 * 模型开始新一轮响应
	 *
	 * @param reqId       customize 关联请求标识（端对端厂商为 null）
	 * @param responseId  customize 响应标识（端对端厂商为 null）
	 * @param utteranceId customize 关联发言标识（端对端厂商为 null）
	 * @param system      是否系统播报轮次（端对端厂商为 false）
	 */
	record ResponseCreated(String reqId, String responseId, String utteranceId, boolean system)
			implements SessionEvent {
	}

	/** 服务端会话配置生效（回传输出采样率） */
	record SessionConfigured(Integer outputSampleRate) implements SessionEvent {
	}

	/** 模型响应音频块（PCM 原始数据，每次均为独立数组，可安全跨线程移交） */
	record BotAudio(byte[] pcm) implements SessionEvent {
	}

	/** 模型本轮响应音频生成完毕 */
	record BotAudioDone(String responseId) implements SessionEvent {
	}

	/** 模型本轮响应完整文本 */
	record BotTranscript(String responseId, String text) implements SessionEvent {
	}

	/**
	 * 本轮响应结束（含被打断取消）
	 *
	 * @param truncated 服务端是否判定本轮<b>非正常完成</b>：response.done 的 response.status
	 *                  非 completed（cancelled=VAD/主动取消打断、incomplete=触顶截断、failed=出错）时为 true。
	 *                  该标志是"这轮被截断"的权威信号，早于且独立于 speech_started 的到达时序，
	 *                  供上层在收尾时据实置位打断状态、修正记录与告警。
	 */
	record ResponseDone(String responseId, boolean truncated) implements SessionEvent {
	}

	record ModelEventsHandled(Runnable action) implements SessionEvent {
	}

	/** 模型请求调用工具 */
	record FunctionCall(FunctionCallRequest request) implements SessionEvent {
	}

	/** 对话出错 */
	record ModelError(String message, boolean reconnectable) implements SessionEvent {
		public ModelError(String message) {
			this(message, false);
		}
	}

	/** 模型连接关闭 */
	record ModelClosed(int code, String reason) implements SessionEvent {
	}

	/** 巡检心跳（由 {@link RealtimeIdleMonitor} 周期投递，静默判定与结束语收尾均在控制线程决策） */
	record IdleTick() implements SessionEvent {
	}

	/** 技能请求固定文本播报 */
	record SkillSpeak(String text) implements SessionEvent {
	}

	/** 技能请求指令驱动播报 */
	record SkillInstruct(String instruction, String fallbackText) implements SessionEvent {
	}

	/** 技能请求队列化固定文本播报：等待当前模型音频播完后再执行，不抢断在途音频 */
	record SkillSpeakQueued(String text) implements SessionEvent {
	}

	/** 技能请求队列化指令驱动播报：等待当前模型音频播完后再执行 */
	record SkillInstructQueued(String instruction, String fallbackText) implements SessionEvent {
	}

	/**
	 * 技能请求缓存音频播报（系统替换）：丢弃音频保持、取消在途候选并作废未到达的候选响应后，
	 * 以独立 playbackId 按 20ms 分块直接播放预合成 PCM（不经模型）。
	 *
	 * @param pcm24kMono16 24kHz／16bit／单声道 s16le PCM（投递时已复制，可安全跨线程移交）
	 * @param text         对应文本（采样率守卫退化朗读与留痕用）
	 * @param label        留痕标签（区分缓存播放与候选，可为空）
	 */
	record SkillSpeakCachedPcm(byte[] pcm24kMono16, String text, String label) implements SessionEvent {
	}

	/**
	 * 技能请求缓冲音频播报（保留候选）：保留候选音频保持，不取消模型响应，不改变候选 responseSeq／botText。
	 *
	 * @param pcm24kMono16 24kHz／16bit／单声道 s16le PCM（投递时已复制，可安全跨线程移交）
	 * @param text         对应文本（采样率守卫退化朗读与留痕用）
	 * @param label        留痕标签（区分缓冲播放与候选，可为空）
	 */
	record SkillSpeakBufferPcm(byte[] pcm24kMono16, String text, String label) implements SessionEvent {
	}

	/**
	 * 缓存音频播放估算完成（由控制线程处理）。
	 * <p>
	 * 媒体管道没有播放完成回调，done 只能按“字节时长 + 尾部余量”有界估算；
	 * playbackId 与当前在播不一致即视为旧 done，不产生任何效果。
	 *
	 * @param playbackId 独立播放序号（与候选 responseSeq 无关）
	 */
	record CachedPlaybackDone(long playbackId) implements SessionEvent {
	}

	/**
	 * 请求音频保持（MODEL 规则异步判定期间暂停投喂模型音频）
	 *
	 * @param timeoutMs 最长保持时间（ms），超时后自动释放缓冲恢复正常投喂
	 * @param prearm    true=预置窗口（转写到达前垫的），最终转写到达时由正式判定接管而不是丢弃；
	 *                  false=正式窗口（原有语义，最终转写按上一轮保持丢弃后由拦截链重新请求）
	 */
	record AudioHoldRequested(long timeoutMs, boolean prearm) implements SessionEvent {
		public AudioHoldRequested(long timeoutMs) {
			this(timeoutMs, false);
		}
	}

	/** 安全门控释放保持音频：discard=true 丢弃，false 放行；由控制线程执行。 */
	record AudioHoldReleased(boolean discard) implements SessionEvent {
	}

	/**
	 * 技能请求挂机（结束语可为空）
	 *
	 * @param closingMessage 结束语（可为空）
	 * @param queued         true=顺延型（AFTER_TURN）：等待模型音频播完后再执行挂机序列；false=阻断型：立即抢断
	 */
	record HangupRequested(String closingMessage, boolean queued) implements SessionEvent {
	}

	/**
	 * 请求转人工（队列排队或直呼分机，目标与“结束后是否回切 AI”均由 {@link TransferRequest} 描述）
	 *
	 * @param request               转接目标（队列名或直呼分机 + 超时 + 结束后是否回切 AI）
	 * @param announceContent       转人工前播报内容（为空则不播报直接转接；非空则先播报、播完再转接）
	 * @param announceByInstruction 播报模式：true=指令驱动模型生成引导语，false=固定话术原文朗读
	 * @param queued                true=顺延型（AFTER_TURN）：等待模型音频播完后再执行转接序列；false=阻断型：立即抢断
	 */
	record TransferRequested(TransferRequest request, String announceContent, boolean announceByInstruction,
			boolean queued) implements SessionEvent {
	}

	/**
	 * 转人工回切：AGI 线程已重建媒体流并绑定新模型，交由控制线程复位轮次并播报承接。
	 */
	record Resumed(RealtimeModelSession modelSession, TransferOutcome outcome) implements SessionEvent {
	}

	/** 模型重连：AGI 线程已在原电话媒体流上绑定新模型。 */
	record ModelReconnected() implements SessionEvent {
	}
}
