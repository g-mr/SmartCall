package com.qidiangk.smart.aster.pojo.vo.attend;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
public class GroupAttendVO implements Serializable {

    /**
     * 坐席号码
     */
    @Schema(description = "坐席号码")
    private String membername;
    /**
     * 坐席账号/手机号
     */
    @Schema(description = "坐席账号/手机号")
    private String name;
    /**
     * 是否手机坐席
     */
    @Schema(description = "是否手机坐席")
    private Boolean mobile;
    /**
     * 绑定的线路
     */
    @Schema(description = "绑定的线路")
    private String lineName;
    /**
     * 是否暂停（0-未暂停，1-暂停）
     */
    @Schema(description = "是否暂停（0-未暂停，1-暂停）")
    private Boolean paused;

}
