package com.qidiangk.smart.aster.dbs.entity.agent;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 用户画像模版
 *
 * @author mr.g
 */
@Data
@Table(value = "call_agent_profile")
@EqualsAndHashCode(callSuper = true)
public class AgentProfileDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "画像模版ID")
    private Long id;
    /**
     * 标题
     */
    @Schema(description = "标题")
    @NotBlank(message = "标题 不能为空")
    private String title;
    /**
     * 用户画像模版
     */
    @Column(isLarge = true)
    @Schema(description = "用户画像模版")
    private String template;
    /**
     * 是否启用
     */
    @Schema(description = "是否启用")
    private Boolean enabled;

    /**
     * 姓名占位符
     */
    @Schema(description = "姓名占位符")
    private String name;

}
