package com.qidiangk.smart.aster.pojo.vo.attend;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 坐席上线运行态：上线成功后回传给前端的完整接听状态信息。
 *
 * @author mr.g
 */
@Data
@Schema(description = "坐席上线运行态")
public class AgentOnlineVO implements Serializable {

    @Schema(description = "当前绑定线路ID")
    private String lineId;
    @Schema(description = "当前接听模式（EXTENSION|MOBILE）")
    private String mode;
    @Schema(description = "坐席绑定手机号")
    private String mobilePhone;
    @Schema(description = "是否纯手机坐席（无 SIP 分机）")
    private Boolean isMobile;
}
