package com.qidiangk.smart.aster.realtime.knowledge.retriever;

import com.qidiangk.smart.aster.constants.SearchModeEnum;
import com.qidiangk.smart.aster.realtime.knowledge.dto.SearchConfig;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 检索请求（厂商中立）
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class KbQuery {

    /** 已上下文化的检索问题（通道 I 为窗口化拼接，通道 T 为模型给的参数） */
    private String query;
    /** 返回片段数（来自 AgentKnowledgeDO.topNumber） */
    private Integer topK;
    /** 相似度阈值（部分来源服务端过滤，否则客户端过滤） */
    private Double similarity;
    /** 检索方式 embedding/keywords/hybrid */
    private SearchModeEnum mode;
    /** 来源专属配置 */
    private SearchConfig config;
}
