package com.qidiangk.smart.aster.realtime.model;

import com.qidiangk.smart.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.smart.aster.dbs.entity.model.ModelDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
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
public class RealtimeSessionConfig {

    /** 电话场景默认采样率（8kHz 16位单声道 PCM） */
    public static final int DEFAULT_SAMPLE_RATE = 8000;

    /** 智能体ID */
    private Long agentId;

    /** 厂商标识（字典 MODEL_PROVIDER，用于策略路由） */
    private String provider;

    /** 模型名称 */
    private String model;

    /** API KEY */
    private String apiKey;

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
    @Schema(description = "静默提示几次挂机")
    private Integer idleHangupCount;

    /**
     * 静默挂机结束语，为空代表由模型自动生成
     */
    @Schema(description = "静默挂机结束语")
    private String idleHangupText;

    /**
     * 模型特异性参数
     * <br/>
     * Omni:turnDetectionType(server_vad/semantic_vad);
     * <br/>
     * Audio:enableSpeechEmotion/maxHistoryTurns/turnDetectionType(server_vad/smart_turn)/
     * voiceprintAudioUrls(仅smart_turn,说话人增强声纹URL,≤5个)/enableSearch(联网搜索,与tools互斥)/searchEnableSource(返回搜索来源)
     */
    @Schema(description = "模型特异性参数")
    private Map<String, Object> modelParams = new HashMap<>(0);

    /**
     * Function Calling 工具定义列表（OpenAI Realtime tools 结构）
     * <br/>
     * 为空则不下发 tools，模型不触发工具调用
     */
    private List<Map<String, Object>> tools = new ArrayList<>();

    /**
     * 从智能体配置构建会话配置
     */
    public static RealtimeSessionConfig from(AgentDO agent, ModelDO modelDO, Map<String, Object> dynamicVars) {
        RealtimeSessionConfig config = new RealtimeSessionConfig()
                .setGreeting(StringSubstitutor.replace(agent.getGreeting(), dynamicVars))
                .setAgentId(agent.getId())
                .setProvider(agent.getProvider())
                .setModel(modelDO.getModel())
                .setApiKey(modelDO.getApiKey())
                .setUrl(modelDO.getUrl())
                .setVoice(agent.getVoice())
                .setInstructions(StringSubstitutor.replace(agent.getInstructions(), dynamicVars))
                .setTurnDetectionThreshold(agent.getTurnDetectionThreshold())
                .setSilenceDurationMs(agent.getSilenceDurationMs())
                .setIdleTimeoutMs(agent.getIdleTimeoutMs())
                .setIdleHangupCount(agent.getIdleHangupCount())
                .setIdleHangupText(StringSubstitutor.replace(agent.getIdleHangupText(), dynamicVars));
        if (Fc.notNull(agent.getModelParams())) {
            config.setModelParams(agent.getModelParams());
        }
        return config;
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
