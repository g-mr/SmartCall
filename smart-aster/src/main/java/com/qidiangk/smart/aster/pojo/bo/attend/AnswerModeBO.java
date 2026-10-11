package com.qidiangk.smart.aster.pojo.bo.attend;

import com.qidiangk.smart.common.validated.Mobile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 切换坐席接听模式入参。
 */
@Data
public class AnswerModeBO implements Serializable {

    @Schema(description = "接听模式（EXTENSION|MOBILE）")
    @NotBlank(message = "接听模式不能为空")
    private String mode;

    @Schema(description = "绑定手机号（分机坐席切换手机接听模式时必填）")
    @Mobile
    private String mobilePhone;
}
