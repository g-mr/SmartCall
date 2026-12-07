package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.AudioConfig;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.AudioFormat;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.FunctionDefinition;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.ModelConfig;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.SessionSnapshot.RuntimeConfig;
import com.qidiangk.smart.voice.realtime.model.BoundModel;
import com.qidiangk.smart.voice.realtime.model.ModelAuthType;
import com.qidiangk.smart.voice.realtime.model.ModelSlot;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * customize {@code session.hello} 快照装配器：把厂商中立的 {@link RealtimeSessionConfig}（含 {@link BoundModel} 三槽
 * 与不透明 {@code runtimeConfig}）装配为 Python 严格校验的 {@link SessionSnapshot}（v1，见 {@code session_contract.py}）。
 * <p>
 * <b>运行默认值属于 Java</b>（方案 §6.1 L4／session_contract 头注）：所有通用行为参数必须在快照中<b>显式</b>给出。
 * 各运行选项由 runtimeConfig Map 覆盖（类型化 schema 与构造器见 RealtimeRuntimeConfig），未提供时使用通用默认值。
 * <p>
 * 本类<b>不重复</b> Python 的语义校验（阈值区间/endpoint 形状/槽位组合），只做“缺槽即快速失败”的最小守卫——
 * 公共入口先校验三槽完整性，本类再兜一层，避免让 Python 远端才拒绝缺失模型的快照。
 *
 * @author mr.g
 */
public class CustomizeSnapshotAssembler {

    /** 电话侧输入采样率恒为 8000（{@code AudioConfig.phone_input} 强制）。 */
    public static final int INPUT_SAMPLE_RATE = 8000;
    /** 电话 PCM 边界双向固定 8k；模型接口采样率由绑定 params.sample_rate 独立提供。 */
    public static final int DEFAULT_OUTPUT_SAMPLE_RATE = 8000;

    // ── runtime 默认值（对齐 session-v1.json）──
    private static final double DEF_VAD_THRESHOLD = 0.5;
    private static final double DEF_VAD_DEACTIVATION = 0.35;
    private static final long DEF_VAD_SILENCE_MS = 500;
    private static final long DEF_VAD_MIN_SPEECH_MS = 50;
    private static final long DEF_VAD_PREFIX_PADDING_MS = 500;
    private static final long DEF_IDLE_TIMEOUT_MS = 0;
    private static final int DEF_IDLE_HANGUP_COUNT = 0;
    private static final String DEF_IDLE_PROMPT = "";
    private static final String DEF_IDLE_HANGUP_TEXT = "";
    private static final String DEF_ENDPOINTING_DETECTOR = "multilingual";
    private static final long DEF_ENDPOINTING_MIN_DELAY_MS = 200;
    private static final long DEF_ENDPOINTING_MAX_DELAY_MS = 3000;
    private static final long DEF_INTERRUPT_MIN_DURATION_MS = 200;
    private static final long DEF_INTERRUPT_FALSE_TIMEOUT_MS = 2000;
    private static final long DEF_AEC_DELAY_MS = 100;
    private static final List<String> DEF_BACKCHANNEL_WORDS = List.of();
    private static final long DEF_GREETING_SILENCE_MS = 1000;
    private static final long DEF_GREETING_MEDIA_STABLE_MS = 500;
    private static final long DEF_PREEMPT_MAX_SPEECH_MS = 10000;
    private static final int DEF_PREEMPT_MAX_RETRIES = 3;
    private static final long DEF_PREEMPT_CANDIDATE_TTL_MS = 10000;
    private static final long DEF_PREEMPT_MAX_UNACCEPTED_BYTES = 65536;

    /** 输出采样率（快照 {@code audio.output} 与适配器 {@code getOutputSampleRate} 的单一来源）。 */
    public int outputSampleRate(RealtimeSessionConfig config) {
        return DEFAULT_OUTPUT_SAMPLE_RATE;
    }

    /** 装配 customize 会话快照。 */
    public SessionSnapshot assemble(RealtimeSessionConfig config) {
        if (!"customize".equalsIgnoreCase(config.getProvider())) {
            throw new IllegalStateException("快照装配仅用于 customize，当前 provider=" + config.getProvider());
        }
        BoundModel asr = requireSlot(config, ModelSlot.ASR);
        BoundModel llm = requireSlot(config, ModelSlot.LLM);
        BoundModel tts = requireSlot(config, ModelSlot.TTS);

        SessionSnapshot snapshot = new SessionSnapshot()
                .setSchemaVersion(1)
                .setSnapshotId(config.getSnapshotId())
                .setProvider(config.getProvider())
                .setInstructions(nz(config.getInstructions()))
                .setGreeting(nz(config.getGreeting()))
                .setResumeAnsweredText(nz(config.getResumeAnsweredFallback()))
                .setResumeUnansweredText(nz(config.getResumeUnansweredFallback()))
                .setRuntime(buildRuntime(config))
                .setAudio(new AudioConfig()
                        .setInput(new AudioFormat().setSampleRate(INPUT_SAMPLE_RATE))
                        .setOutput(new AudioFormat().setSampleRate(outputSampleRate(config))))
                .setRealtime(null)
                .setStt(toModelConfig(asr))
                .setLlm(toModelConfig(llm))
                .setTts(toModelConfig(tts))
                .setTools(toTools(config.getTools()))
                .setToolChoice("auto");
        return snapshot;
    }

    // ─────────────────────────── runtime ───────────────────────────

    private RuntimeConfig buildRuntime(RealtimeSessionConfig config) {
        Map<String, Object> rt = config.getRuntimeConfig() == null ? Map.of() : config.getRuntimeConfig();
        Map<String, Object> vadRt = sub(rt, "vad");
        Map<String, Object> preemptiveRt = sub(rt, "preemptive");
        Map<String, Object> gateRt = sub(rt, "speaker_gate");

        SessionSnapshot.VadConfig vad = new SessionSnapshot.VadConfig()
                .setThreshold(getDouble(config.getTurnDetectionThreshold(), DEF_VAD_THRESHOLD))
                .setDeactivationThreshold(getDouble(vadRt, "deactivation_threshold", DEF_VAD_DEACTIVATION))
                .setSilenceDurationMs(getLong(config.getSilenceDurationMs(), DEF_VAD_SILENCE_MS))
                .setMinSpeechDurationMs(getLong(vadRt, "min_speech_duration_ms", DEF_VAD_MIN_SPEECH_MS))
                .setPrefixPaddingMs(getLong(vadRt, "prefix_padding_ms", DEF_VAD_PREFIX_PADDING_MS));

        // idle 超时/次数/文案取自智能体列（runtime_config JSON 不存 hangup 子树）；缺省用默认。
        SessionSnapshot.IdleConfig idle = new SessionSnapshot.IdleConfig()
                .setTimeoutMs(getLong(config.getIdleTimeoutMs(), DEF_IDLE_TIMEOUT_MS))
                .setHangupCount((int) getLong(config.getIdleHangupCount(), DEF_IDLE_HANGUP_COUNT))
                .setPrompt(Fc.isNotBlank(config.getIdlePromptFallback()) ? config.getIdlePromptFallback() : DEF_IDLE_PROMPT)
                .setHangupText(Fc.isNotBlank(config.getIdleHangupText()) ? config.getIdleHangupText() : DEF_IDLE_HANGUP_TEXT);

        Map<String, Object> endpointRt = sub(rt, "endpointing");
        SessionSnapshot.EndpointingConfig endpointing = new SessionSnapshot.EndpointingConfig()
                .setMode(getString(endpointRt, "mode", "fixed"))
                .setDetector(getString(endpointRt, "detector", DEF_ENDPOINTING_DETECTOR))
                .setMinDelayMs(getLong(endpointRt, "min_delay_ms", DEF_ENDPOINTING_MIN_DELAY_MS))
                .setMaxDelayMs(getLong(endpointRt, "max_delay_ms", DEF_ENDPOINTING_MAX_DELAY_MS));

        Map<String, Object> interruptRt = sub(rt, "interruption");
        SessionSnapshot.InterruptionConfig interruption = new SessionSnapshot.InterruptionConfig()
                .setEnabled(getBool(interruptRt, "enabled", true))
                .setMode(getString(interruptRt, "mode", "vad"))
                .setMinDurationMs(getLong(interruptRt, "min_duration_ms", DEF_INTERRUPT_MIN_DURATION_MS))
                .setMinWords((int) getLong(interruptRt, "min_words", 0))
                .setFalseInterruptionTimeoutMs(getLong(interruptRt, "false_interruption_timeout_ms", DEF_INTERRUPT_FALSE_TIMEOUT_MS))
                .setResumeFalseInterruption(getBool(interruptRt, "resume_false_interruption", true));

        Map<String, Object> aecRt = sub(rt, "aec");
        SessionSnapshot.AecConfig aec = new SessionSnapshot.AecConfig()
                .setEnabled(getBool(aecRt, "enabled", false))
                .setDelayMs(getLong(aecRt, "delay_ms", DEF_AEC_DELAY_MS))
                .setNoiseSuppression(getBool(aecRt, "noise_suppression", true))
                .setHighPass(getBool(aecRt, "high_pass", true))
                .setWarmupMs(getLong(aecRt, "warmup_ms", 0));

        Map<String, Object> textRt = sub(rt, "text_processing");
        SessionSnapshot.TextProcessingConfig textProcessing = new SessionSnapshot.TextProcessingConfig()
                .setTransliterateNumbers(getBool(textRt, "transliterate_numbers", false))
                .setBackchannelWords(getStringList(textRt, "backchannel_words", DEF_BACKCHANNEL_WORDS));

        Map<String, Object> greetingRt = sub(rt, "greeting_timing");
        SessionSnapshot.GreetingTimingConfig greetingTiming = new SessionSnapshot.GreetingTimingConfig()
                .setSilenceMs(getLong(greetingRt, "silence_ms", DEF_GREETING_SILENCE_MS))
                .setMediaStableMs(getLong(greetingRt, "media_stable_ms", DEF_GREETING_MEDIA_STABLE_MS));

        // preemptive 开关及明细由本次会话的 runtimeConfig 提供。
        SessionSnapshot.PreemptiveConfig preemptive = new SessionSnapshot.PreemptiveConfig()
                .setEnabled(getBool(preemptiveRt, "enabled", false))
                .setPreemptiveTts(getBool(preemptiveRt, "preemptive_tts", false))
                .setMaxSpeechDurationMs(getLong(preemptiveRt, "max_speech_duration_ms", DEF_PREEMPT_MAX_SPEECH_MS))
                .setMaxRetries((int) getLong(preemptiveRt, "max_retries", DEF_PREEMPT_MAX_RETRIES))
                .setCandidateTtlMs(getLong(preemptiveRt, "candidate_ttl_ms", DEF_PREEMPT_CANDIDATE_TTL_MS))
                .setMaxUnacceptedBytes(getLong(preemptiveRt, "max_unaccepted_bytes", DEF_PREEMPT_MAX_UNACCEPTED_BYTES));

        return new RuntimeConfig()
                .setIdle(idle).setVad(vad).setEndpointing(endpointing).setInterruption(interruption)
                .setAec(aec).setTextProcessing(textProcessing).setGreetingTiming(greetingTiming)
                .setPreemptive(preemptive)
                .setSpeakerGate(new SessionSnapshot.SpeakerGateConfig()
                        .setEnabled(getBool(gateRt, "enabled", true))
                        .setThreshold(getDouble(gateRt, "threshold", 0.52))
                        .setWindowMs(Math.toIntExact(getLong(gateRt, "window_ms", 1000)))
                        .setEnrollMinMs(Math.toIntExact(getLong(gateRt, "enroll_min_ms", 1000)))
                        .setEnrollQualityCos(getDouble(gateRt, "enroll_quality_cos", 0.55))
                        .setUnlockCos(getDouble(gateRt, "unlock_cos", 0.45))
                        .setUnlockCount(Math.toIntExact(getLong(gateRt, "unlock_count", 3))));
    }

    // ─────────────────────────── 模型槽 ───────────────────────────

    private ModelConfig toModelConfig(BoundModel bm) {
        Map<String, Object> params = bm.getParams() == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(bm.getParams());
        return new ModelConfig()
                .setProvider(bm.getProvider().getKey())
                .setAdapter(bm.getAdapter() == null ? null : bm.getAdapter().getCode())
                .setModel(bm.getModel())
                .setEndpoint(bm.getEndpoint())
                .setAuth(buildAuth(bm))
                .setParams(params)
                .setVoice(bm.getVoice());
    }

    /**
     * 按 {@link BoundModel#getAuthType()} 构造 session_contract 的判别式 auth 联合（键名逐一对齐 Auth 子模型）。
     * 凭证仅在此内存装配、经 WSS 下发 Python，禁止入日志（{@code BoundModel} 已将其排除出 toString）。
     */
    private Map<String, Object> buildAuth(BoundModel bm) {
        ModelAuthType type = bm.getAuthType() == null ? ModelAuthType.API_KEY : bm.getAuthType();
        if (type == ModelAuthType.NONE) { return Map.of("type", type.getCode()); }
        Map<String, Object> auth = bm.getAuthConfig() == null ? new LinkedHashMap<>() : bm.getAuthConfig().toMap();
        auth.put("type", type.getCode());
        return auth;
    }

    private List<FunctionDefinition> toTools(List<Map<String, Object>> tools) {
        List<FunctionDefinition> out = new ArrayList<>();
        if (Fc.isEmpty(tools)) {
            return out;
        }
        for (Map<String, Object> t : tools) {
            out.add(new FunctionDefinition()
                    .setType(asString(t.get("type")) == null ? "function" : asString(t.get("type")))
                    .setName(asString(t.get("name")))
                    .setDescription(asString(t.get("description")))
                    .setParameters(asMap(t.get("parameters"))));
        }
        return out;
    }

    // ─────────────────────────── 工具方法 ───────────────────────────

    private static BoundModel requireSlot(RealtimeSessionConfig config, ModelSlot slot) {
        BoundModel bm = config.boundModel(slot);
        if (bm == null) {
            throw new IllegalStateException("customize 缺少模型槽: " + slot.getSlot());
        }
        return bm;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String firstNonBlank(String a, String b) {
        return Fc.isNotBlank(a) ? a : b;
    }

    private static String asString(Object v) {
        return (v instanceof String s) ? s : null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object v) {
        return (v instanceof Map) ? (Map<String, Object>) v : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> sub(Map<String, Object> m, String key) {
        if (m == null) {
            return Map.of();
        }
        Object v = m.get(key);
        return (v instanceof Map) ? (Map<String, Object>) v : Map.of();
    }

    private static double getDouble(Map<String, Object> m, String k, double def) {
        Object v = m.get(k);
        return (v instanceof Number n) ? n.doubleValue() : def;
    }

    private static double getDouble(Number n, double def) {
        return n == null ? def : n.doubleValue();
    }

    private static long getLong(Map<String, Object> m, String k, long def) {
        Object v = m.get(k);
        return (v instanceof Number n) ? n.longValue() : def;
    }

    private static long getLong(Number n, long def) {
        return n == null ? def : n.longValue();
    }

    private static boolean getBool(Map<String, Object> m, String k, boolean def) {
        Object v = m.get(k);
        return (v instanceof Boolean b) ? b : def;
    }

    private static String getString(Map<String, Object> m, String k, String def) {
        Object v = m.get(k);
        return (v instanceof String s && !s.isBlank()) ? s : def;
    }

    private static List<String> getStringList(Map<String, Object> m, String k, List<String> def) {
        Object v = m.get(k);
        if (v instanceof List<?> list) {
            List<String> out = new ArrayList<>(list.size());
            for (Object o : list) {
                if (o instanceof String s) {
                    out.add(s);
                }
            }
            return out;
        }
        return def;
    }
}
