package com.qidiangk.smart.aster.dbs.entity.agent;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.handler.JacksonTypeHandler;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.aster.constants.DictTypeConstants;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.dictbind.annotation.Dict;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

import java.util.Map;

/**
 * 智能体对话机器人
 *
 * @author mr.g
 */
@Data
@Table(value = "call_agent")
@EqualsAndHashCode(callSuper = true)
public class AgentDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "智能体ID 不能为空")
    @Schema(description = "智能体ID")
    private Long id;
    /**
     * 名称
     */
    @Schema(description = "名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "名称 不能为空")
    private String name;
    /**
     * 厂商 字典：MODEL_PROVIDER
     */
    @Schema(description = "厂商")
    @Dict(name = DictTypeConstants.MODEL_PROVIDER)
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "厂商 不能为空")
    private String provider;

    @Schema(description = "APP KEY")
    private String apiKey;

    @Schema(description = "请求地址")
    private String url;
    /**
     * 描述
     */
    @Schema(description = "描述")
    private String description;
    /**
     * 模型名称
     */
    @Schema(description = "模型名称")
    private String model;
    /**
     * 音色
     */
    @Schema(description = "音色")
    private String voice;
    /**
     * 开场语 为空则由模型先开口
     */
    @Schema(description = "开场语 为空则由模型先开口")
    private String greeting;
    /**
     * 提示词
     */
    @Column(isLarge = true)
    @Schema(description = "提示词")
    private String instructions;
    /**
     * VAD 检测阈值 [-1.0, 1.0]，值越低越灵敏，嘈杂环境建议调高
     */
    @Schema(description = "VAD 检测阈值 [-1.0, 1.0]，值越低越灵敏，嘈杂环境建议调高")
    private Double turnDetectionThreshold;
    /**
     * VAD 断句静音时长（ms） 取值范围 [200, 6000]
     */
    @Schema(description = "VAD 断句静音时长（ms） 取值范围 [200, 6000]")
    private Integer silenceDurationMs;
    /**
     * 静默引导超时（ms） [5000, 30000]
     */
    @Schema(description = "静默引导超时（ms） [5000, 30000]")
    private Integer idleTimeoutMs;
    /**
     * 静默提示几次挂机
     */
    @Schema(description = "静默提示几次挂机")
    private Integer idleHangupCount;
    /**
     * 静默挂机结束语 为空由模型自动生成
     */
    @Schema(description = "静默挂机结束语 为空由模型自动生成")
    private String idleHangupText;
    /**
     * 模型特异性参数（model_params JSON 列）
     * <br/>
     * Omni:turnDetectionType(server_vad/semantic_vad);
     * <br/>
     * Audio:enableSpeechEmotion/maxHistoryTurns/turnDetectionType(server_vad/smart_turn)
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "模型特异性参数")
    private Map<String, Object> modelParams;
    /**
     * 状态 （0：未启用 1：启用）
     */
    @Schema(description = "状态 （0：未启用 1：启用）")
    private Boolean status;

}
