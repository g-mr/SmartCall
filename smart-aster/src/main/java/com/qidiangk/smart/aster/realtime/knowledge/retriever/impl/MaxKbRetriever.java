package com.qidiangk.smart.aster.realtime.knowledge.retriever.impl;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.realtime.knowledge.dto.SearchConfig;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbChunk;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbRetrievalException;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KnowledgeRetriever;
import com.qidiangk.smart.maxkb.api.feign.KnowledgeSearchClient;
import com.qidiangk.smart.maxkb.api.feign.dto.KbHitTestDTO;
import com.qidiangk.smart.maxkb.api.feign.dto.KbParagraphVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.util.rsp.R;

import java.util.List;
import java.util.Objects;

/**
 * MaxKB 检索来源（P1 参考实现）：经 smart-maxkb-api 的 Feign 客户端 {@link KnowledgeSearchClient} 调 hit_test（只检索不生成）。
 * <br/>
 * 全局无状态单例；per-KB 的 workspaceId/knowledgeId/topK/similarity/mode 全部经 {@link KbQuery} 传入。
 * MaxKB 的 baseUrl/账号/Token 鉴权、内部 hybrid→MaxKB blend 的术语映射全部内聚在 smart-maxkb 侧，本类不感知（红线 R12）。
 * <br/>
 * 异常收敛：配置缺失抛 {@link KbRetrievalException}；Feign 超时/熔断/业务 code≠200 由上游 try/catch 兜底为 fail-open（R6）。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MaxKbRetriever implements KnowledgeRetriever {

    private final KnowledgeSearchClient knowledgeSearchClient;

    @Override
    public KbSourceEnum source() {
        return KbSourceEnum.MAXKB;
    }

    @Override
    public KbResult retrieve(KbQuery query) {
        SearchConfig sc = query.getConfig();
        if (sc == null || StrUtil.isBlank(sc.getKnowledgeId())) {
            throw new KbRetrievalException("MaxKB 检索配置缺失 knowledgeId");
        }
        KbHitTestDTO req = new KbHitTestDTO();
        req.setWorkspaceId(StrUtil.blankToDefault(sc.getWorkspaceId(), "default"));
        req.setKnowledgeId(sc.getKnowledgeId());
        req.setQueryText(query.getQuery());
        req.setTopNumber(query.getTopK());
        req.setSimilarity(query.getSimilarity());
        // 透传内部值 embedding/keywords/hybrid；hybrid→blend 映射在 smart-maxkb 侧完成
        req.setSearchMode(query.getMode() == null ? null : query.getMode().maxKBMode());


        R<List<KbParagraphVO>> rsp = knowledgeSearchClient.hitTest(req);
        List<KbParagraphVO> paragraphs = (rsp == null || rsp.getData() == null) ? List.of() : rsp.getData();

        List<KbChunk> chunks = paragraphs.stream()
                .map(p -> new KbChunk().setTitle(p.getTitle()).setContent(p.getContent()).setScore(p.getSimilarity()))
                .toList();
        Double best = paragraphs.stream()
                .map(KbParagraphVO::getSimilarity)
                .filter(Objects::nonNull)
                .max(Double::compare)
                .orElse(null);
        return new KbResult().setChunks(chunks).setBestScore(best);
    }
}
