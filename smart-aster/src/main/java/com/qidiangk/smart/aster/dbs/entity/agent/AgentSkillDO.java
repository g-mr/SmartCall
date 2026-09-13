package com.qidiangk.smart.aster.dbs.entity.agent;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.handler.JacksonTypeHandler;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.aster.constants.SkillHookPointEnum;
import com.qidiangk.smart.aster.constants.SkillTypeEnum;
import com.qidiangk.smart.aster.realtime.skill.dto.ActionDTO;
import com.qidiangk.smart.aster.realtime.skill.dto.RuleDTO;
import com.qidiangk.smart.common.validated.InEnum;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 智能体对话机器人
 *
 * @author mr.g
 */
@Data
@Table(value = "call_agent_skill")
@EqualsAndHashCode(callSuper = true)
public class AgentSkillDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "技能ID 不能为空")
    @Schema(description = "技能ID")
    private Long id;
    /**
     * 所属智能体ID（call_agent.id）
     */
    @Schema(description = "所属智能体ID（call_agent.id）")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "所属智能体ID 不能为空")
    private Long agentId;
    /**
     * 技能名称
     */
    @Schema(description = "技能名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "技能名称 不能为空")
    private String skillName;
    /**
     * 技能编码；拦截技能为空。工具型为模型路由键，同一智能体内须唯一且蛇形命名（如 query_order）
     */
    @Schema(description = "技能编码；工具型为模型路由键，同一智能体内须唯一且蛇形命名（如 query_order）")
    private String skillCode;
    /**
     * 技能描述
     * <br/>
     * 工具型技能关键的触发条件
     */
    @Schema(description = "技能描述")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "技能描述 不能为空")
    private String description;
    /**
     * 技能类型
     */
    @Schema(description = "技能类型")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "技能类型 不能为空")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = SkillTypeEnum.class)
    private SkillTypeEnum skillType;
    /**
     * 钩子挂载点
     * <br/>
     * 工具型为 NULL
     * <br/>
     * 拦截型技能根据不同的挂载点可以满足的不同的执行动作：
     * <br/>
     * 电话接通、模型回复前、电话结束的情况下是不能执行指令驱动播报、播放固定话术
     * <br/>
     * 电话结束的情况也不能执行挂机了
     *
     */
    @Schema(description = "钩子挂载点；工具型为 NULL")
    @InEnum(groups = {Validation.Create.class, Validation.Update.class}, value = SkillHookPointEnum.class)
    private SkillHookPointEnum hookPoint;
    /**
     * 触发条件
     * <br/>
     * 工具型技能可以为 NULL
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "触发条件")
    @Valid
    private RuleDTO conditionJson;
    /**
     * 动作配置
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "动作配置")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "执行动作 不能为空")
    @Valid
    private ActionDTO actionJson;
    /**
     * 链内执行顺序，越小越先执行（拦截器链按此升序）；工具型恒为 0
     */
    @Schema(description = "链内执行顺序，越小越先执行（拦截器链按此升序）；工具型恒为 0")
    private Integer orderNo;
    /**
     * 是否启用
     */
    @Schema(description = "是否启用")
    private Boolean enabled;

}
