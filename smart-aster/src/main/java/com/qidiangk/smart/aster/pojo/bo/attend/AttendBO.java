package com.qidiangk.smart.aster.pojo.bo.attend;

import com.qidiangk.smart.common.validated.Mobile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

@Data
public class AttendBO implements Serializable {

    @Schema(description = "号码")
    @NotBlank(message = "号码不可为空")
    private String id;
    @Schema(description = "用户名")
    private String username;
    @Schema(description = "密码")
    private String password;
    @Schema(description = "绑定手机号（纯手机坐席必填；分机坐席选填，填写后可切换手机接听模式）")
    @Mobile
    private String mobilePhone;
    @Schema(description = "是否纯手机坐席（无分机，仅通过绑定手机号接听）")
    private Boolean mobile;
}
