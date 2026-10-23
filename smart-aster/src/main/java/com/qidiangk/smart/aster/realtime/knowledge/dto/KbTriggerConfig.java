package com.qidiangk.smart.aster.realtime.knowledge.dto;

import lombok.Data;

import java.util.List;

/**
 * 知识库门控规则（仅 trigger_type=interceptor 用），存 call_agent_knowledge.trigger_config JSON 列。
 * <br/>
 * 会话级控制（冷却/去重）不在此，统一由拦截器每轮判定并存于 TurnContext.attributes（见 KbConstants）。
 *
 * @author mr.g
 */
@Data
public class KbTriggerConfig {

    /** 关键词与疑问词的组合逻辑：OR(默认,召回优先) / AND / KEYWORD_ONLY */
    private String logic = "OR";
    /** 本库领域关键词（精度主判据） */
    private List<String> keywords;
    /** 疑问词（召回扩展） */
    private List<String> questionMarkers;
    /** 寒暄/确认停用词（命中直接跳过；null→平台默认 KbConstants.DEFAULT_STOPWORDS） */
    private List<String> stopwords;
    /** 排除模式（如“转人工/投诉”，命中跳过，交给 skill 或放行） */
    private List<String> excludePatterns;
    /** 最短实质长度（null→平台默认 KbConstants.DEFAULT_MIN_LENGTH） */
    private Integer minLength;
    /** 轮次窗口下界（null→不限） */
    private Integer turnMin;
    /** 轮次窗口上界（null→不限） */
    private Integer turnMax;
}
