package com.qidiangk.smart.aster.realtime.knowledge.dto;

import lombok.Data;

import java.util.Map;

/**
 * 知识库检索配置（各来源通用），存 call_agent_knowledge.search_config JSON 列。
 * <br/>
 * MaxKB 来源仅需 workspaceId/knowledgeId 定位知识库，baseUrl/账号/Token 由 smart-maxkb 的
 * MaxKBProperty + @Token 全局托管，不进 per-KB 配置。
 *
 * @author mr.g
 */
@Data
public class SearchConfig {

    // ── source=1 MaxKB（走 smart-maxkb Feign → hit_test）──
    /** hit_test path 参数 workspace_id（MaxKB 工作空间，默认 "default"） */
    private String workspaceId;
    /** hit_test path 参数 knowledge_id（MaxKB 知识库 UUID） */
    private String knowledgeId;

    // ── source=99 自定义三方 HTTP（P2）──
    /** 检索接口地址 */
    private String url;
    /** GET/POST（默认 POST） */
    private String method;
    /** 请求头（含鉴权等敏感信息，严禁日志输出） */
    private Map<String, String> headers;
    /** 用户问题在请求体/查询串中的字段名（默认 "query"） */
    private String queryParamName;
    /** 附加固定请求参数（topK/mode 等透传） */
    private Map<String, Object> extraBody;
    /** 响应中片段数组的取值路径（如 "data.records"，点号/下标路径） */
    private String resultPath;
    /** 片段标题字段名（默认 "title"） */
    private String titleField;
    /** 片段正文字段名（默认 "content"） */
    private String contentField;
    /** 片段分数字段名（默认 "score"，缺省则不做阈值过滤） */
    private String scoreField;
    /** 单次检索超时（默认见 KbConstants） */
    private Integer timeoutMs;

    // ── source=0 系统（本期留口）──
    /** 系统知识库标识 */
    private String systemKbId;
}
