package com.qidiangk.smart.aster.pojo.vo.agent;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 用户画像模版列表 VO
 *
 * @author mr.g
 */
@Data
@Schema(description = "用户画像模版列表 VO")
public class AgentProfileListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "画像模版ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;

    @Schema(description = "创建人")
    private Long createUser;

    @Schema(description = "创建人姓名")
    private String createUserName;

    /**
     * 扩展参数/字典翻译
     **/
    @Column(ignore = true)
    private Map<String, Object> params = new HashMap<>();

}
