package com.qidiangk.smart.maxkb.api.feign.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库命中测试(hit_test)检索请求（smart-aster 侧由 KbQuery + SearchConfig 组装）
 *
 * @author mr.g
 */
@Data
public class KbHitTestDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** → hit_test path workspace_id */
    private String workspaceId;
    /** → hit_test path knowledge_id */
    private String knowledgeId;
    /** → body query_text */
    private String queryText;
    /** → body top_number(1~10000) */
    private Integer topNumber;
    /** → body similarity(0~2) */
    private Double similarity;
    /** 内部检索方式(embedding/keywords/hybrid)；smart-maxkb 侧映射 hybrid→blend 后入 body search_mode */
    private String searchMode;
}
