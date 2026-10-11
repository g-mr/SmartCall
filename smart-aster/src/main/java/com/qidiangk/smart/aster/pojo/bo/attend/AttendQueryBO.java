package com.qidiangk.smart.aster.pojo.bo.attend;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 坐席查询条件
 *
 * @author mr.g
 */
@Data
public class AttendQueryBO implements Serializable {

    @Schema(description = "号码")
    private String id;
    @Schema(description = "是否手机坐席")
    private Boolean mobile;
    @Schema(description = "注册状态")
    private Boolean registerState;
}
