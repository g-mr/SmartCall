package com.qidiangk.smart.maxkb.client.po.knowledge;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * hit_test 响应段落；camelCase 字段由全局 Jackson SNAKE_CASE 策略自动反序列化（document_name→documentName 等），仅取 RAG 所需
 *
 * @author mr.g
 */
@Data
public class KbParagraphDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 段落ID */
    private String id;
    /** 段落正文 */
    private String content;
    /** 段落标题 */
    private String title;
    /** ← document_name 文档名 */
    private String documentName;
    /** ← knowledge_name 知识库名 */
    private String knowledgeName;
    /** 相似度得分 */
    private Double similarity;
    /** ← comprehensive_score 综合得分（blend 模式可 >1） */
    private Double comprehensiveScore;
}
