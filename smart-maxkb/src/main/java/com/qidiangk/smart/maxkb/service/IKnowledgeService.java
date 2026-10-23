package com.qidiangk.smart.maxkb.service;

import com.qidiangk.smart.maxkb.api.feign.dto.KbHitTestDTO;
import com.qidiangk.smart.maxkb.api.feign.dto.KbParagraphVO;
import com.qidiangk.smart.maxkb.pojo.vo.SelectVO;

import java.util.List;

/**
 * 知识库检索服务
 *
 * @author mr.g
 */
public interface IKnowledgeService {

    /**
     * 知识库命中测试(hit_test)：只检索不生成
     *
     * @param req 检索请求
     * @return 命中段落
     */
    List<KbParagraphVO> hitTest(KbHitTestDTO req);

    /**
     * 知识库下拉列表（用于智能体绑定 MaxKB 知识库时选择）
     *
     * @return 知识库下拉项
     */
    List<SelectVO> select();
}
