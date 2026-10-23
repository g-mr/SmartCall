package com.qidiangk.smart.aster.realtime.knowledge.retriever.impl;

import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KnowledgeRetriever;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 系统内置知识库检索来源（本期留口，未接入）：返回空结果 + warn，由调用方 fail-open 放行模型自答（R6）。
 * <br/>
 * 仍注册为 Bean，使 {@code KbRetrieverFactory} 收录 source=0，避免误配系统来源时抛"未支持的检索来源"硬失败；
 * 后续接入系统检索时替换本实现即可，装配与调用链无需改动。
 *
 * @author mr.g
 */
@Slf4j
@Component
public class SystemKbRetriever implements KnowledgeRetriever {

    @Override
    public KbSourceEnum source() {
        return KbSourceEnum.SYSTEM;
    }

    @Override
    public KbResult retrieve(KbQuery query) {
        log.warn("[KB] 系统知识库检索来源未接入, 返回空结果(fail-open), query={}",
                query == null ? null : query.getQuery());
        return new KbResult();
    }
}
