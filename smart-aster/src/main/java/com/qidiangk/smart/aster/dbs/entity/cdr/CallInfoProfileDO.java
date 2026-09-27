package com.qidiangk.smart.aster.dbs.entity.cdr;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 用户画像
 *
 * @author mr.g
 */
@Data
@Table(value = "call_info_profile")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallInfoProfileDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "画像ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callInfoId;

    @Schema(description = "用户姓名")
    private String name;

    @Schema(description = "用户画像信息")
    private String profileInfo;
}
