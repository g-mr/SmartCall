package com.qidiangk.smart.voice.realtime.model;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import lombok.ToString;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 端对端实时对话会话配置（厂商中立的值对象）
 * <br/>
 * 屏蔽具体厂商实体（如智能体 DO），高层编排与低层厂商适配器均只依赖本配置（依赖倒置）。
 *
 * @author mr.g
 */
@Slf4j
@Data
@Accessors(chain = true)
@ToString(onlyExplicitlyIncluded = true)
public class RealtimeSessionConfig {

    /** 为空时兼容历史配置：customize 表示 Python，其他表示 Java 模型插件。 */
    private ExecutionMode executionMode;

    /** 本通电话的初始变量，仅允许可快照化的数据；框架不解释业务属性。 */
    private Map<String, Object> variables = new HashMap<>();

    public ExecutionMode effectiveExecutionMode() {
        return executionMode != null ? executionMode : "customize".equalsIgnoreCase(provider)
                ? ExecutionMode.PYTHON_AGENT : ExecutionMode.JAVA_REALTIME;
    }

    private static final JsonMapper SNAPSHOTS = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    /** 与宿主持久对象及后续编辑隔离，包含嵌套的厂商参数和工具 schema。 */
    public RealtimeSessionConfig copy() { return SNAPSHOTS.convertValue(this, RealtimeSessionConfig.class); }

    /** 电话场景默认采样率（8kHz 16位单声道 PCM） */
    public static final int DEFAULT_SAMPLE_RATE = 8000;

    /** 不透明的运行配置标识，不携带业务实体身份。 */
    @ToString.Include
    private String snapshotId = java.util.UUID.randomUUID().toString();

    /**
     * 不透明的会话稳定标识（跨 generation 不变），由编排层在建会话时注入。
     * <br/>
     * 与 {@link #snapshotId}（每次配置快照/恢复都变化）不同：需要贯穿整通、跨转人工恢复保持稳定的逻辑键
     * （如 customize 的控制面绑定、中继频道、LiveKit dispatch metadata、WS envelope.sessionId）用本字段；
     * 端对端厂商忽略本字段。框架不解释其内容。
     */
    @ToString.Include
    private String sessionId;

    /** 中立的会话归属元数据，宿主在映射业务配置时提供，不依赖请求线程上下文。 */
    private String tenant = "default";
    private String agentId;

    /**
     * 媒体代次（厂商中立，从 1 起）：每次转人工回切由编排层 {@code RealtimeCallSession.openModel} 递增并注入，
     * 供<b>按代次重建会话</b>的 provider 消费——customize 据此对齐 {@code envelope.generation} 与 {@code cmd.resume}
     * 的 {@code nextGeneration==generation+1} 校验、区分 fresh（gen==1）与 resume（gen>1）建连；端对端厂商忽略本字段。
     * 框架不解释其内容，仅在 {@code openModel} 内 {@code ++generation} 后、{@code createSession} 前同步写入（同 AGI 线程）。
     */
    private int generation = 1;

    /** 业务文本由宿主提供，框架不解释其内容。 */
    private String idlePromptInstruction;
    private String idlePromptFallback;
    private String idleClosingInstruction;
    private String idleClosingFallback;
    private String resumeAnsweredInstruction;
    private String resumeAnsweredFallback;
    private String resumeUnansweredInstruction;
    private String resumeUnansweredFallback;

    /** 厂商标识（字典 MODEL_PROVIDER，用于策略路由） */
    private String provider;

    /** 模型名称 */
    private String model;

    /** 自定义服务地址（为空走厂商默认地址） */
    private String url;

    /** 音色 */
    private String voice;

    /** 系统提示词 */
    private String instructions;

    /**
     * 开场语（渲染后的最终文本，为空则由模型基于提示词主动开场）
     * <br/>
     * 会话启动后由系统内部自动注入对话流，作为第一轮模型响应自然朗读，
     * 外部调用方无需显式驱动播报
     */
    private String greeting;

    /** 服务端 VAD 检测阈值 */
    private Double turnDetectionThreshold;

    /** VAD 断句静音时长（ms） */
    private Integer silenceDurationMs;

    /** 静默引导超时（ms），null 或 ≤0 代表禁用静默监控 */
    private Integer idleTimeoutMs;

    /**
     * 连续静默几次后挂机，null 或 ≤0 代表只引导不挂机
     */
    private Integer idleHangupCount;

    /**
     * 静默挂机结束语，为空代表由模型自动生成
     */
    private String idleHangupText;

    /**
     * 模型特异性参数
     * <br/>
     * Omni:turnDetectionType(server_vad/semantic_vad);
     * <br/>
     * Audio:enableSpeechEmotion/maxHistoryTurns/turnDetectionType(server_vad/smart_turn)/
     * voiceprintAudioUrls(仅smart_turn,说话人增强声纹URL,≤5个)/enableSearch(联网搜索,与tools互斥)/searchEnableSource(返回搜索来源)
     */
    private Map<String, Object> modelParams = new HashMap<>(0);

    /**
     * Function Calling 工具定义列表（OpenAI Realtime tools 结构）
     * <br/>
     * 为空则不下发 tools，模型不触发工具调用
     */
    private List<Map<String, Object>> tools = new ArrayList<>();

    /**
     * 模型绑定快照（按 provider 归槽）。
     * <br/>
     * 端对端 provider 使用 realtime 槽，凭证由该槽的认证配置提供；
     * customize 有 llm／asr／tts 三条，由 customize 适配器按槽消费。装配时整体深拷贝，与宿主编辑隔离。
     */
    private List<BoundModel> models = new ArrayList<>();

    /**
     * 通用运行期行为配置（不透明快照；框架不解释，由具体 provider 适配器与媒体组件消费）。
     * <br/>
     * 类型化 schema 与构造器见 {@link RealtimeRuntimeConfig}：idle／vad／endpointing／interruption／aec／
     * text_processing／greeting_timing／preemptive／speaker_gate 共 9 段，经 {@code toMap()} 构造后写入本字段，
     * null 字段不下发即沿用默认值。
     * <br/>
     * customize 据此装配 {@code session.hello} 的 runtime 子树，由宿主 mapper 从智能体运行配置与预生成开关位归并而来；
     * Java 媒体层 {@code SpeakerGate} 消费 vad／speaker_gate 段。厂商专有参数仍走 {@link #modelParams}。
     */
    private Map<String, Object> runtimeConfig = new HashMap<>(0);

    /** 按槽位取绑定模型（realtime／llm／asr／tts）；不存在返回 null。 */
    public BoundModel boundModel(ModelSlot slot) {
        if (Fc.isEmpty(models) || slot == null) {
            return null;
        }
        return models.stream()
                .filter(m -> slot == m.getSlot())
                .findFirst().orElse(null);
    }

    /** 从 realtime 槽的认证配置读取 API Key，供 Java 模型适配器使用。 */
    public String realtimeApiKey() {
        BoundModel binding = boundModel(ModelSlot.REALTIME);
        if (binding == null || binding.getAuthConfig() == null) {
            return null;
        }
        ModelAuthType type = binding.getAuthType();
        if (type != null && type != ModelAuthType.API_KEY) {
            return null;
        }
        return binding.getAuthConfig().getApiKey();
    }

    /** 是否配置了工具调用 */
    public boolean hasTools() {
        return Fc.isNotEmpty(tools);
    }

    /** 是否配置了开场语 */
    public boolean hasGreeting() {
        return Fc.isNotBlank(greeting);
    }

    /** 静默引导是否启用（超时值有效） */
    public boolean isIdleEnabled() {
        return Fc.notNull(idleTimeoutMs) && idleTimeoutMs > 0;
    }

    /** 静默挂机是否启用（需静默引导启用且次数有效） */
    public boolean isIdleHangupEnabled() {
        return isIdleEnabled() && Fc.notNull(idleHangupCount) && idleHangupCount > 0;
    }

    /** 是否配置了静默挂机结束语 */
    public boolean hasIdleHangupText() {
        return Fc.isNotBlank(idleHangupText);
    }
}
