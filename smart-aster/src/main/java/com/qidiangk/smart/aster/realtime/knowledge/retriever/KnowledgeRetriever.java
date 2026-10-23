package com.qidiangk.smart.aster.realtime.knowledge.retriever;

import com.qidiangk.smart.aster.constants.KbSourceEnum;

/**
 * 知识库检索来源抽象（厂商中立）。
 * <br/>
 * 实现须自带超时与异常收敛：内部失败一律抛 {@link KbRetrievalException} 或返回空 {@link KbResult}，
 * 不得把底层异常/长阻塞透传给调用方（调用方据此 fail-open）。
 *
 * @author mr.g
 */
public interface KnowledgeRetriever {

    /** 本实现支持的来源 */
    KbSourceEnum source();

    /**
     * 同步检索（调用方负责在业务线程池并行调度与超时控制）。
     *
     * @return 命中片段；无命中返回 chunks 为空的 KbResult（不返回 null）
     */
    KbResult retrieve(KbQuery query);
}
