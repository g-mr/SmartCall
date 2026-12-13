package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonMerge;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.List;

/** 可选运行配置。建会话时补齐默认值，同一份快照用于媒体处理和 Python 协议。 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RealtimeRuntimeConfig {

	/** 静默监控：超时引导与连续静默挂机。 */
	@JsonMerge
	private IdleConfig idle;
	/** 本地 Silero VAD 切段参数（供声纹/归档）；服务端 VAD 端点裁决走模型绑定参数，二者独立。 */
	@JsonMerge
	private VadConfig vad;
	/** 端点裁决（turn detection）：检测器与最小/最大延迟。 */
	@JsonMerge
	private EndpointingConfig endpointing;
	/** 打断（插话）治理：开关、确认门槛与误打断恢复。 */
	@JsonMerge
	private InterruptionConfig interruption;
	/** 回声消除（AEC）：开关、参考延迟、降噪/高通与预热窗。 */
	@JsonMerge
	private AecConfig aec;
	/** 文本处理：数字转读与附和词白名单。 */
	@JsonProperty("text_processing")
	@JsonMerge
	private TextProcessingConfig textProcessing;
	/** 开场语播报时机：静默等待与媒体稳定等待。 */
	@JsonProperty("greeting_timing")
	@JsonMerge
	private GreetingTimingConfig greetingTiming;
	/** 预生成（抢跑）：开关、预合成 TTS、重试与候选读预算。 */
	@JsonMerge
	private PreemptiveConfig preemptive;
	/** 声纹门控（防旁人误打断）：开关与注册/判决/换人解锁参数。 */
	@JsonProperty("speaker_gate")
	@JsonMerge
	private SpeakerGateConfig speakerGate;

	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** 仅在会话入口补齐缺省值，持久化的 JSON 仍仅含已设置项。 */
	static RealtimeRuntimeConfig resolve(RealtimeRuntimeConfig options) {
		var vad = new VadConfig().setThreshold(0.5).setSilenceDurationMs(500L);
		vad.setDeactivationThreshold(0.35).setMinSpeechDurationMs(50L).setPrefixPaddingMs(500L);
		var preemptive = new PreemptiveConfig().setEnabled(false).setPreemptiveTts(false);
		preemptive.setMaxSpeechDurationMs(10000L).setMaxRetries(3).setCandidateTtlMs(10000L).setMaxUnacceptedBytes(65536L);
		var gate = new SpeakerGateConfig().setEnabled(true);
		gate.setThreshold(0.52).setWindowMs(1000).setEnrollMinMs(1000).setEnrollQualityCos(0.55)
				.setUnlockCos(0.45).setUnlockCount(3);
		var defaults = new RealtimeRuntimeConfig()
				.setIdle(new IdleConfig().setTimeoutMs(0L).setHangupCount(0).setPrompt("").setHangupText(""))
				.setVad(vad)
				.setEndpointing(new EndpointingConfig().setMode("fixed").setDetector("multilingual")
						.setMinDelayMs(200L).setMaxDelayMs(3000L))
				.setInterruption(new InterruptionConfig().setEnabled(true).setMode("vad").setMinDurationMs(200L)
						.setMinWords(0).setFalseInterruptionTimeoutMs(2000L).setResumeFalseInterruption(true))
				.setAec(new AecConfig().setEnabled(false).setDelayMs(100L).setNoiseSuppression(true)
						.setHighPass(true).setWarmupMs(0L))
				.setTextProcessing(new TextProcessingConfig().setTransliterateNumbers(false).setBackchannelWords(List.of()))
				.setGreetingTiming(new GreetingTimingConfig().setSilenceMs(1000L).setMediaStableMs(500L))
				.setPreemptive(preemptive)
				.setSpeakerGate(gate);
		try {
			return JSON.updateValue(defaults, options);
		} catch (JsonMappingException invalid) {
			throw new IllegalArgumentException("运行配置无法装配", invalid);
		}
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class IdleConfig {
		/** 静默引导超时（ms），0 禁用静默监控。 */
		@JsonProperty("timeout_ms")
		private Long timeoutMs;
		/** 连续静默几次后挂机，0 只引导不挂机。 */
		@JsonProperty("hangup_count")
		private Integer hangupCount;
		/** 静默引导兜底文案（模型不可用时朗读）。 */
		private String prompt;
		/** 静默挂机结束语兜底（为空由模型生成）。 */
		@JsonProperty("hangup_text")
		private String hangupText;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class VadOptions {
		/** VAD 去激活阈值（0~1，<threshold），概率低于此值判为静音（滞回）。 */
		@JsonProperty("deactivation_threshold")
		private Double deactivationThreshold;
		/** 最短语音时长（ms），短于此值的语音段忽略（防误触）。 */
		@JsonProperty("min_speech_duration_ms")
		private Long minSpeechDurationMs;
		/** 语音段前置保留时长（ms），回溯保留 onset 前音频避免截断首字。 */
		@JsonProperty("prefix_padding_ms")
		private Long prefixPaddingMs;
	}

	@Data
	@EqualsAndHashCode(callSuper = true)
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class VadConfig extends VadOptions {
		/** VAD 激活阈值（0~1），语音概率≥此值判为说话；customize 须 0<threshold<1。 */
		private Double threshold;
		/** 断句静音时长（ms），连续静音超过此值判定一句话结束。 */
		@JsonProperty("silence_duration_ms")
		private Long silenceDurationMs;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class EndpointingConfig {
		/** 恒为 {@code "fixed"}。 */
		private String mode;
		/** 端点检测器：{@code multilingual} 多语言语义端点模型／{@code vad} 纯 VAD／{@code stt} 基于识别文本。 */
		private String detector;
		/** 端点判定最小延迟（ms），检测到结束后至少等待此时长。 */
		@JsonProperty("min_delay_ms")
		private Long minDelayMs;
		/** 端点判定最大延迟（ms），超过强制结束；须 ≥ min_delay_ms。 */
		@JsonProperty("max_delay_ms")
		private Long maxDelayMs;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class InterruptionConfig {
		/** 是否允许用户打断模型播报。 */
		private Boolean enabled;
		/** 恒为 {@code "vad"}。 */
		private String mode;
		/** 触发打断所需最短语音时长（ms），过滤短促噪声。 */
		@JsonProperty("min_duration_ms")
		private Long minDurationMs;
		/** 触发打断所需最少词数，0 不限制。 */
		@JsonProperty("min_words")
		private Integer minWords;
		/** 误打断判定窗（ms），打断后此时长内无有效语音视为误打断。 */
		@JsonProperty("false_interruption_timeout_ms")
		private Long falseInterruptionTimeoutMs;
		/** 误打断后是否恢复原播报。 */
		@JsonProperty("resume_false_interruption")
		private Boolean resumeFalseInterruption;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class AecConfig {
		/** 是否启用回声消除。 */
		private Boolean enabled;
		/** 回声参考流延迟对齐（ms）。 */
		@JsonProperty("delay_ms")
		private Long delayMs;
		/** 是否启用降噪。 */
		@JsonProperty("noise_suppression")
		private Boolean noiseSuppression;
		/** 是否启用高通滤波。 */
		@JsonProperty("high_pass")
		private Boolean highPass;
		/** AEC 预热窗（ms）；话路侧已消回声时下发 0，避免开场白前几秒被静音不识别。 */
		@JsonProperty("warmup_ms")
		private Long warmupMs;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class TextProcessingConfig {
		/** 是否将数字转读为中文播报（如订单号）。 */
		@JsonProperty("transliterate_numbers")
		private Boolean transliterateNumbers;
		/** 附和词白名单（如“嗯”“哦”），纯附和不算打断；须 FINAL 转写确认。 */
		@JsonProperty("backchannel_words")
		private List<String> backchannelWords;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class GreetingTimingConfig {
		/** 开场语前静默等待（ms）。 */
		@JsonProperty("silence_ms")
		private Long silenceMs;
		/** 接通后媒体流稳定等待（ms），稳定后再播报开场语。 */
		@JsonProperty("media_stable_ms")
		private Long mediaStableMs;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class PreemptiveOptions {
		/** 预生成对应的最大语音时长（ms）。 */
		@JsonProperty("max_speech_duration_ms")
		private Long maxSpeechDurationMs;
		/** 预生成最大重试次数（1~3）。 */
		@JsonProperty("max_retries")
		private Integer maxRetries;
		/** 候选有效期（ms，≤10000），过期未采纳即作废。 */
		@JsonProperty("candidate_ttl_ms")
		private Long candidateTtlMs;
		/** Java 授权前 LLM 增量读预算上限（字节，≤65536），超出暂停等 response.accepted。 */
		@JsonProperty("max_unaccepted_bytes")
		private Long maxUnacceptedBytes;
	}

	@Data
	@EqualsAndHashCode(callSuper = true)
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class PreemptiveConfig extends PreemptiveOptions {
		/** 是否启用预生成（用户说话时提前生成回复候选）。 */
		private Boolean enabled;
		/** 是否预合成 TTS 音频，须 enabled=true。 */
		@JsonProperty("preemptive_tts")
		private Boolean preemptiveTts;
	}

	@Data
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class SpeakerGateOptions {
		/** 声纹接受余弦阈值（0~1）；短窗 accept-only：cos≥τ 提前接受，不提前拒绝。 */
		private Double threshold;
		/** 声纹判决满窗时长（ms），恒 1000。 */
		@JsonProperty("window_ms")
		private Integer windowMs;
		/** 主叫声纹注册最短音频时长（ms，1000~3000）。 */
		@JsonProperty("enroll_min_ms")
		private Integer enrollMinMs;
		/** 注册质量余弦下限（0~1），低于此值拒绝注册。 */
		@JsonProperty("enroll_quality_cos")
		private Double enrollQualityCos;
		/** 合法换人解锁余弦阈值（0~1）。 */
		@JsonProperty("unlock_cos")
		private Double unlockCos;
		/** 触发解锁所需连续命中次数。 */
		@JsonProperty("unlock_count")
		private Integer unlockCount;
	}

	@Data
	@EqualsAndHashCode(callSuper = true)
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Accessors(chain = true)
	public static class SpeakerGateConfig extends SpeakerGateOptions {
		/** 是否启用声纹门控（防旁人误打断）。 */
		private Boolean enabled;
	}

}
