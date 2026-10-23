package com.qidiangk.smart.maxkb.api.feign.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库命中段落（仅保留 RAG 所需字段，MaxKB 其余字段忽略）
 *
 * @author mr.g
 */
@Data
public class KbParagraphVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 段落ID */
    private String id;
    /** 段落正文（RAG 核心） */
    private String content;
    /** 段落标题 */
    private String title;
    /** 文档名（溯源） */
    private String documentName;
    /** 知识库名 */
    private String knowledgeName;
    /** 相似度得分 */
    private Double similarity;
}
