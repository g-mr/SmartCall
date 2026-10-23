package com.qidiangk.smart.maxkb.controller.api;

import com.qidiangk.smart.maxkb.api.feign.KnowledgeSearchClient;
import com.qidiangk.smart.maxkb.api.feign.dto.KbHitTestDTO;
import com.qidiangk.smart.maxkb.api.feign.dto.KbParagraphVO;
import com.qidiangk.smart.maxkb.service.IKnowledgeService;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.jpower.core.util.rsp.R;

import java.util.List;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * 知识库检索 Feign 端点
 *
 * @author mr.g
 */
@Hidden
@RestController
@RequestMapping("/feign/knowledge")
@RequiredArgsConstructor
public class KnowledgeClientController implements KnowledgeSearchClient {

    private final IKnowledgeService knowledgeService;

    /**
     * 知识库命中测试(hit_test)：只检索不生成，返回命中段落（按 similarity 降序）
     *
     * @param req 检索请求
     * @return 命中段落列表
     */
    @Override
    @PostMapping(value = "/hitTest", produces = APPLICATION_JSON_VALUE)
    public R<List<KbParagraphVO>> hitTest(@RequestBody KbHitTestDTO req) {
        return R.data(knowledgeService.hitTest(req));
    }
}
