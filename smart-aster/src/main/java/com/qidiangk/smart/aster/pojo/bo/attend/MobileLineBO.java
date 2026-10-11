package com.qidiangk.smart.aster.pojo.bo.attend;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 切换手机坐席绑定线路入参。
 */
@Data
public class MobileLineBO implements Serializable {

    @Schema(description = "坐席ID")
    @NotBlank(message = "坐席ID不可为空")
    private String agentId;

    @Schema(description = "新线路ID")
    @NotBlank(message = "线路ID不可为空")
    private String lineId;
}
