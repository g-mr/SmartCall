package com.qidiangk.smart.voice.realtime.remoteagent.protocol;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * Java 权威会话快照，1:1 镜像 Python session_contract.py 的 SessionConfig，精确产出精确校验。
 *
 * @author mr.g
 * @see ControlCodec
 */
@Data
@Accessors(chain = true)
public class SessionSnapshot {

    /** 契约版本，恒为 1（对应 Python {@code schemaVersion: Literal[1]}）。 */
    private int schemaVersion = 1;
    private String snapshotId;
    /** 厂商标识；customize 走 stt/llm/tts 三槽，端对端走 realtime 单槽。 */
    private String provider;
    private String instructions;
    private String greeting;
    @JsonProperty("resume_answered_text")
    private String resumeAnsweredText;
    @JsonProperty("resume_unanswered_text")
    private String resumeUnansweredText;
    private RuntimeConfig runtime;
    private AudioConfig audio;
    /** 端对端单槽；customize 恒为 null。 */
    private ModelConfig realtime;
    private ModelConfig stt;
    private ModelConfig llm;
    private ModelConfig tts;
    private List<FunctionDefinition> tools;
    /** {@code "auto"|"none"|"required"} 字符串，或 {@link FunctionChoice} 对象（Python 侧为二者联合）。 */
    private Object toolChoice;

    @Data
    @Accessors(chain = true)
    public static class RuntimeConfig {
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
        @JsonProperty("speaker_gate")
        private SpeakerGateConfig speakerGate;
    }

    @Data
    @Accessors(chain = true)
    public static class SpeakerGateConfig {
        private boolean enabled = true;
        private double threshold = 0.52;
        @JsonProperty("window_ms")
        private int windowMs = 1000;
        @JsonProperty("enroll_min_ms")
        private int enrollMinMs = 1000;
        @JsonProperty("enroll_quality_cos")
        private double enrollQualityCos = 0.55;
        @JsonProperty("unlock_cos")
        private double unlockCos = 0.45;
        @JsonProperty("unlock_count")
        private int unlockCount = 3;
    }

    @Data
    @Accessors(chain = true)
    public static class IdleConfig {
        @JsonProperty("timeout_ms")
        private long timeoutMs;
        @JsonProperty("hangup_count")
        private int hangupCount;
        private String prompt;
        @JsonProperty("hangup_text")
        private String hangupText;
    }

    @Data
    @Accessors(chain = true)
    public static class VadConfig {
        private double threshold;
        @JsonProperty("deactivation_threshold")
        private double deactivationThreshold;
        @JsonProperty("silence_duration_ms")
        private long silenceDurationMs;
        @JsonProperty("min_speech_duration_ms")
        private long minSpeechDurationMs;
        @JsonProperty("prefix_padding_ms")
        private long prefixPaddingMs;
    }

    @Data
    @Accessors(chain = true)
    public static class EndpointingConfig {
        /** 恒为 {@code "fixed"}。 */
        private String mode;
        /** {@code "multilingual"|"vad"|"stt"}。 */
        private String detector;
        @JsonProperty("min_delay_ms")
        private long minDelayMs;
        @JsonProperty("max_delay_ms")
        private long maxDelayMs;
    }

    @Data
    @Accessors(chain = true)
    public static class InterruptionConfig {
        private boolean enabled;
        /** 恒为 {@code "vad"}。 */
        private String mode;
        @JsonProperty("min_duration_ms")
        private long minDurationMs;
        @JsonProperty("min_words")
        private int minWords;
        @JsonProperty("false_interruption_timeout_ms")
        private long falseInterruptionTimeoutMs;
        @JsonProperty("resume_false_interruption")
        private boolean resumeFalseInterruption;
    }

    @Data
    @Accessors(chain = true)
    public static class AecConfig {
        private boolean enabled;
        @JsonProperty("delay_ms")
        private long delayMs;
        @JsonProperty("noise_suppression")
        private boolean noiseSuppression;
        @JsonProperty("high_pass")
        private boolean highPass;
        @JsonProperty("warmup_ms")
        private long warmupMs;
    }

    @Data
    @Accessors(chain = true)
    public static class TextProcessingConfig {
        @JsonProperty("transliterate_numbers")
        private boolean transliterateNumbers;
        @JsonProperty("backchannel_words")
        private List<String> backchannelWords;
    }

    @Data
    @Accessors(chain = true)
    public static class GreetingTimingConfig {
        @JsonProperty("silence_ms")
        private long silenceMs;
        @JsonProperty("media_stable_ms")
        private long mediaStableMs;
    }

    @Data
    @Accessors(chain = true)
    public static class PreemptiveConfig {
        private boolean enabled;
        @JsonProperty("preemptive_tts")
        private boolean preemptiveTts;
        @JsonProperty("max_speech_duration_ms")
        private long maxSpeechDurationMs;
        @JsonProperty("max_retries")
        private int maxRetries;
        @JsonProperty("candidate_ttl_ms")
        private long candidateTtlMs;
        @JsonProperty("max_unaccepted_bytes")
        private long maxUnacceptedBytes;
    }

    @Data
    @Accessors(chain = true)
    public static class AudioConfig {
        private AudioFormat input;
        private AudioFormat output;
    }

    /** 音频格式；注意此子树用 camelCase（{@code sampleRate}），与 runtime/model 子树的 snake_case 不同。 */
    @Data
    @Accessors(chain = true)
    public static class AudioFormat {
        /** {@code 8000|16000|24000|48000}。 */
        private int sampleRate;
        /** 恒为 1（单声道）。 */
        private int channels = 1;
        /** 恒为 {@code "s16le"}。 */
        private String encoding = "s16le";
    }

    /**
     * 单槽模型配置。{@code auth} 取判别式联合（{@code type} ∈ api_key/aliyun_ak/aliyun_token/doubao_app），
     * 因形状随 type 变化且由装配器按 {@code BoundModel.authType} 内联构造，这里用有序 Map 承载而非再建 4 个子类；
     * 键名须与 session_contract.py 的 Auth 子模型逐一对齐（{@code api_key}/{@code ak_id}/{@code ak_secret}/{@code appkey}/
     * {@code token_endpoint}/{@code region}/{@code token}/{@code expires_at}/{@code app_id}/{@code access_token}）。
     */
    @Data
    @Accessors(chain = true)
    public static class ModelConfig {
        private String provider;
        /** 迁移期为空时省略，保持历史快照形状。 */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String adapter;
        private String model;
        private String endpoint;
        private Map<String, Object> auth;
        private Map<String, Object> params;
        private String voice;
    }

    @Data
    @Accessors(chain = true)
    public static class FunctionDefinition {
        /** 恒为 {@code "function"}。 */
        private String type = "function";
        private String name;
        private String description;
        /** JSON Schema，须为 {@code {"type":"object", ...}}。 */
        private Map<String, Object> parameters;
    }

    @Data
    @Accessors(chain = true)
    public static class FunctionChoice {
        /** 恒为 {@code "function"}。 */
        private String type = "function";
        private String name;
    }
}
