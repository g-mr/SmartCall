package com.qidiangk.smart.aster.realtime.knowledge.retriever;

import com.qidiangk.smart.aster.constants.KbSourceEnum;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 检索来源路由工厂：Spring 收集所有 {@link KnowledgeRetriever} 实现，按 {@link KnowledgeRetriever#source()} 建索引。
 * <br/>
 * 全局单例、无状态；各来源实现亦为无状态单例，per-KB 参数一律经 {@link KbQuery} 传入（符合无可变实例字段红线）。
 *
 * @author mr.g
 */
@Component
public class KbRetrieverFactory {

    private final Map<KbSourceEnum, KnowledgeRetriever> registry;

    public KbRetrieverFactory(List<KnowledgeRetriever> retrievers) {
        this.registry = retrievers.stream()
                .collect(Collectors.toMap(KnowledgeRetriever::source, r -> r));
    }

    /**
     * 按来源取检索器。
     *
     * @param source 知识库来源
     * @return 对应检索器
     * @throws KbRetrievalException 来源未接入（由调用方 fail-open 收敛）
     */
    public KnowledgeRetriever get(KbSourceEnum source) {
        KnowledgeRetriever retriever = registry.get(source);
        if (retriever == null) {
            throw new KbRetrievalException("未支持的检索来源: " + source);
        }
        return retriever;
    }
}
