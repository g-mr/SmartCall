package com.qidiangk.smart.aster.dbs.entity.model;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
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

/**
 * 音色
 *
 * @author mr.g
 */
@Data
@Table(value = "call_model_voice")
@EqualsAndHashCode(callSuper = true)
public class ModelVoiceDO extends TenantEntity {

    /**
     * ID
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "音色ID 不能为空")
    @Schema(description = "音色ID")
    private Long id;
    /**
     * 音色名称
     */
    @Schema(description = "音色名称")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "音色名称 不能为空")
    private String name;
    /**
     * 音色描述
     */
    @Schema(description = "音色描述")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "音色描述 不能为空")
    private String description;
    /**
     * 模型ID
     */
    @Schema(description = "模型ID")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "模型ID 不能为空")
    private Long modelId;
    /**
     * 音色文件
     */
    @Schema(description = "音色文件")
    @NotNull(groups = Validation.Update.class, message = "音色文件 不能为空")
    private String voiceFile;
    /**
     * 音色ID，传递给模型的值
     */
    @Schema(description = "音色ID，传递给模型的值")
    private String voiceId;
    /**
     * 创建类型 字典：VOICE_CREATE_TYPE
     */
    @Schema(description = "创建类型")
    @Dict(name = DictTypeConstants.VOICE_CREATE_TYPE)
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "创建类型 不能为空")
    private Integer createType;

}
