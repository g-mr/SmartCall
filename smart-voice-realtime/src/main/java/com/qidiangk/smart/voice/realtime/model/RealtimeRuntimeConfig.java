package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.json.JsonMapper;
import lombok.Data;
import lombok.experimental.Accessors;
import java.util.List;
import java.util.Map;

/** 通用运行选项 DTO。null 表示沿用技术默认值；厂商专有参数仍放模型 params。 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RealtimeRuntimeConfig {

        private IdleConfig idle;
        private VadConfig vad;
        private EndpointingConfig endpointing;
        private InterruptionConfig interruption;
        private AecConfig aec;
        @JsonProperty("text_processing")
        private TextProcessingConfig textProcessing;
        @JsonProperty("greeting_timing")
        private GreetingTimingConfig greetingTiming;
        private PreemptiveConfig preemptive;
    
    public Map<String, Object> toMap() {
        return JsonMapper.builder().build().convertValue(this, new TypeReference<>() { });
    }


    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class IdleConfig {
        @JsonProperty("timeout_ms")
        private Long timeoutMs;
        @JsonProperty("hangup_count")
        private Integer hangupCount;
        private String prompt;
        @JsonProperty("hangup_text")
        private String hangupText;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class VadConfig {
        private Double threshold;
        @JsonProperty("deactivation_threshold")
        private Double deactivationThreshold;
        @JsonProperty("silence_duration_ms")
        private Long silenceDurationMs;
        @JsonProperty("min_speech_duration_ms")
        private Long minSpeechDurationMs;
        @JsonProperty("prefix_padding_ms")
        private Long prefixPaddingMs;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class EndpointingConfig {
        /** 恒为 {@code "fixed"}。 */
        private String mode;
        /** {@code "multilingual"|"vad"|"stt"}。 */
        private String detector;
        @JsonProperty("min_delay_ms")
        private Long minDelayMs;
        @JsonProperty("max_delay_ms")
        private Long maxDelayMs;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class InterruptionConfig {
        private Boolean enabled;
        /** 恒为 {@code "vad"}。 */
        private String mode;
        @JsonProperty("min_duration_ms")
        private Long minDurationMs;
        @JsonProperty("min_words")
        private Integer minWords;
        @JsonProperty("false_interruption_timeout_ms")
        private Long falseInterruptionTimeoutMs;
        @JsonProperty("resume_false_interruption")
        private Boolean resumeFalseInterruption;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class AecConfig {
        private Boolean enabled;
        @JsonProperty("delay_ms")
        private Long delayMs;
        @JsonProperty("noise_suppression")
        private Boolean noiseSuppression;
        @JsonProperty("high_pass")
        private Boolean highPass;
        @JsonProperty("warmup_ms")
        private Long warmupMs;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class TextProcessingConfig {
        @JsonProperty("transliterate_numbers")
        private Boolean transliterateNumbers;
        @JsonProperty("backchannel_words")
        private List<String> backchannelWords;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class GreetingTimingConfig {
        @JsonProperty("silence_ms")
        private Long silenceMs;
        @JsonProperty("media_stable_ms")
        private Long mediaStableMs;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Accessors(chain = true)
    public static class PreemptiveConfig {
        private Boolean enabled;
        @JsonProperty("preemptive_tts")
        private Boolean preemptiveTts;
        @JsonProperty("max_speech_duration_ms")
        private Long maxSpeechDurationMs;
        @JsonProperty("max_retries")
        private Integer maxRetries;
        @JsonProperty("candidate_ttl_ms")
        private Long candidateTtlMs;
        @JsonProperty("max_unaccepted_bytes")
        private Long maxUnacceptedBytes;
    }

}
