package com.qidiangk.smart.aster.realtime.knowledge.retriever;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 单个知识片段（厂商中立）
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class KbChunk {

    /** 片段标题 */
    private String title;
    /** 片段正文（RAG 核心） */
    private String content;
    /** 相似度得分（可空：来源无分数时） */
    private Double score;
}
