package com.qidiangk.smart.aster.pojo.vo.variable;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import com.qidiangk.smart.aster.constants.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import top.jpower.core.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 智能体变量列表 VO
 *
 * @author mr.g
 */
@Data
@Schema(description = "智能体变量列表 VO")
public class VariableListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "变量ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "接口地址")
    private String url;

    @Schema(description = "请求方式")
    @Dict(name = DictTypeConstants.REQUEST_METHODE)
    private String method;

    @Schema(description = "状态 （0：未启用 1：启用）")
    private Boolean status;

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
