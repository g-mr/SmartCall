package com.qidiangk.smart.aster.pojo.vo.agent;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import com.qidiangk.smart.aster.constants.KbTriggerTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import top.jpower.core.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 智能体知识库列表 VO
 * <br/>
 * 仅承载列表展示所需字段，刻意排除 searchConfig / triggerConfig 两个 JSON 大字段（详情接口再返回），
 * 满足"列表接口用 VO 承载 + SQL 层字段投影最小化传输"规范。
 *
 * @author mr.g
 */
@Data
@Schema(description = "智能体知识库列表 VO")
public class AgentKnowledgeListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    private Long id;

    @Schema(description = "所属智能体ID")
    private Long agentId;

    @Schema(description = "知识库编码")
    private String code;

    @Schema(description = "知识库名称")
    private String name;

    @Schema(description = "知识库描述")
    private String description;

    @Schema(description = "触发通道：interceptor=拦截器门控 / function=模型工具调用")
    private KbTriggerTypeEnum triggerType;

    @Schema(description = "知识库来源")
    @Dict(name = "KNOWLEDGE_SOURCE")
    private Integer source;

    @Schema(description = "检索方式")
    @Dict(name = "KNOWLEDGE_SEARCH_MODE")
    private String searchMode;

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
