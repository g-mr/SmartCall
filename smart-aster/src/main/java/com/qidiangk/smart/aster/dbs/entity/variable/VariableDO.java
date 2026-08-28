package com.qidiangk.smart.aster.dbs.entity.variable;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.handler.JacksonTypeHandler;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.aster.pojo.dto.VariableInfoDTO;
import com.qidiangk.smart.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

import java.util.List;
import java.util.Map;

/**
 * 智能体变量
 *
 * @author mr.g
 */
@Data
@Table(value = "call_variable")
@EqualsAndHashCode(callSuper = true)
public class VariableDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "变量ID 不能为空")
    @Schema(description = "变量ID")
    private Long id;
    /**
     * 名称
     */
    @Schema(description = "名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "名称 不能为空")
    private String name;
    /**
     * 接口地址
     */
    @Schema(description = "接口地址")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "接口地址 不能为空")
    private String url;
    /**
     * 请求方式
     */
    @Schema(description = "请求方式")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "请求方式 不能为空")
    private String method;
    /**
     * 请求头（{} 键值对，由前端自定义）
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "请求头")
    private Map<String, String> headers;
    /**
     * 请求参数（{} 键值对，由前端自定义）
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "请求参数")
    private Map<String, Object> forms;
    /**
     * 变量信息（[{}] 结构固定：label/value/type）
     */
    @Column(typeHandler = JacksonTypeHandler.class)
    @Schema(description = "变量信息")
    private List<VariableInfoDTO> variableInfo;
    /**
     * 状态 （0：未启用 1：启用）
     */
    @Schema(description = "状态 （0：未启用 1：启用）")
    private Boolean status;

}
