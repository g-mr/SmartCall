package com.qidiangk.smart.maxkb.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.qidiangk.smart.maxkb.api.feign.dto.KbHitTestDTO;
import com.qidiangk.smart.maxkb.api.feign.dto.KbParagraphVO;
import com.qidiangk.smart.maxkb.client.KnowledgeApiClient;
import com.qidiangk.smart.maxkb.client.po.knowledge.HitTestBO;
import com.qidiangk.smart.maxkb.client.po.knowledge.KbParagraphDO;
import com.qidiangk.smart.maxkb.pojo.vo.SelectVO;
import com.qidiangk.smart.maxkb.service.IKnowledgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识库检索服务实现：调 MaxKB hit_test + 内部术语映射（hybrid→blend）+ DO→VO。
 * <br/>
 * 鉴权/baseUrl/Token/重试全部由既有 @Token + MaxKBTokenInterceptor + MaxKBProperty 内聚，本类不感知。
 *
 * @author mr.g
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements IKnowledgeService {

    private final KnowledgeApiClient knowledgeApiClient;

    @Override
    public List<KbParagraphVO> hitTest(KbHitTestDTO req) {
        List<KbParagraphDO> data = knowledgeApiClient.hitTest(
                req.getWorkspaceId(), req.getKnowledgeId(),
                HitTestBO.builder()
                        .queryText(req.getQueryText())
                        .topNumber(req.getTopNumber())
                        .similarity(req.getSimilarity())
                        .searchMode(req.getSearchMode())
                        .build());
        return (data == null ? List.<KbParagraphDO>of() : data).stream()
                .map(d -> BeanUtil.copyProperties(d, KbParagraphVO.class))
                .toList();
    }

    @Override
    public List<SelectVO> select() {
        return knowledgeApiClient.select("default");
    }

}
