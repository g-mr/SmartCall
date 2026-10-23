package com.qidiangk.smart.aster.dbs.entity.agent;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.handler.JacksonTypeHandler;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.constants.KbTriggerTypeEnum;
import com.qidiangk.smart.aster.constants.SearchModeEnum;
import com.qidiangk.smart.aster.realtime.knowledge.dto.KbTriggerConfig;
import com.qidiangk.smart.aster.realtime.knowledge.dto.SearchConfig;
import com.qidiangk.smart.common.validated.InEnum;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.dictbind.annotation.Dict;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 智能体知识库
 *
 * @author mr.g
 */
@Data
@Table(value = "call_agent_knowledge")
@EqualsAndHashCode(callSuper = true)
public class AgentKnowledgeDO extends TenantEntity {

    /**
     * 知识库ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "知识库ID 不能为空")
    @Schema(description = "知识库ID")
    private Long id;
    /**
     * 所属智能体ID（call_agent.id）
     */
    @Schema(description = "所属智能体ID（call_agent.id）")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "所属智能体ID 不能为空")
    private Long agentId;
    /**
     * 知识库编码；function 触发时为模型路由键，同一智能体内须唯一且蛇形命名（如 kb_refund）；interceptor 触发可空
     */
    @Schema(description = "知识库编码；function 触发时为模型路由键，同一智能体内须唯一且蛇形命名；interceptor 触发可空")
    private String code;
    /**
     * 知识库名称（展示用）
     */
    @Schema(description = "知识库名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "知识库名称 不能为空")
    private String name;
    /**
     * 知识库描述；function 触发时作为工具 description（模型判定何时调用的唯一依据）
     */
    @Schema(description = "知识库描述；function 触发时作为模型判定何时调用的依据")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "知识库描述 不能为空")
    private String description;
    /**
     * 触发通道：interceptor=拦截器门控 / function=模型工具调用
     */
    @Schema(description = "触发通道：interceptor=拦截器门控 / function=模型工具调用")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "触发通道 不能为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = KbTriggerTypeEnum.class)
    private KbTriggerTypeEnum triggerType;
    /**
     * 知识库来源：0=系统 1=maxkb 99=自定义
     */
    @Schema(description = "知识库来源")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "知识库来源 不能为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = KbSourceEnum.class)
    @Dict(name = "KNOWLEDGE_SOURCE")
    private Integer source;
    /**
     * 检索配置（各来源通用）；maxkb 存 workspaceId/knowledgeId
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "检索配置（各来源通用）")
    private SearchConfig searchConfig;
    /**
     * 门控规则；仅 triggerType=interceptor 用，function 触发为 null
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "门控规则（仅 trigger_type=interceptor 用）")
    @Valid
    private KbTriggerConfig triggerConfig;
    /**
     * 检索相似度阈值（0.00-1.00；MaxKB混合模式综合得分(0.00-2.00)可 >1）；低于此值视为未命中，fail-open 放行模型自答
     */
    @Schema(description = "检索相似度阈值")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "检索阈值 不能为空")
    private Double similarity;
    /**
     * 检索返回片段数（top-k）
     */
    @Schema(description = "检索返回片段数（top-k）")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "检索片段数 不能为空")
    private Integer topNumber;
    /**
     * 检索方式：embedding=向量 / keywords=全文关键词 / hybrid=混合（MaxKB 侧映射为 blend）
     */
    @Schema(description = "检索方式")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "检索方式 不能为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = SearchModeEnum.class)
    @Dict(name = "KNOWLEDGE_SEARCH_MODE")
    private String searchMode;
    /**
     * 是否启用
     */
    @Schema(description = "是否启用")
    private Boolean enabled;

}
