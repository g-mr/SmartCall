package com.qidiangk.smart.aster.realtime.knowledge.retriever.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSON;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.realtime.knowledge.dto.SearchConfig;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbChunk;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbRetrievalException;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KnowledgeRetriever;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义三方 HTTP 检索来源（source=99）：按 {@link SearchConfig} 用 Hutool {@link HttpUtil} 发请求，
 * 把三方响应解析为统一的 {@link KbChunk} 列表。
 * <br/>
 * 请求组装：{@code extraBody} 打底 + {@code queryParamName} 承载检索问题；GET 挂查询串，POST（默认）发 JSON body；
 * {@code headers} 原样注入（可能含鉴权密钥，<b>严禁日志输出</b>，红线 R11）；{@code timeoutMs} 硬超时
 * （未配则对齐 {@link KbConstants#RETRIEVE_TIMEOUT_MS}，确保端到端不超整体检索预算）。
 * <br/>
 * 响应解析：{@code resultPath} 点号路径取片段数组（如 {@code data.records}，留空则以根为数组），
 * 逐项按 {@code titleField/contentField/scoreField}（默认 title/content/score）映射；无正文的项跳过；
 * {@code scoreField} 缺字段则 score=null（不做阈值过滤，交 {@link KbResult#hit} 放行）。
 * <br/>
 * 异常收敛（红线 R6）：url 缺失抛 {@link KbRetrievalException}；超时/连接失败抛 {@link KbRetrievalException}
 * 由上游 fail-open 计入 error；<b>非 2xx / 解析失败 → 空结果 + warn</b>（不阻断通话）。
 * <br/>
 * 全局无状态单例；per-KB 配置全部经 {@link KbQuery#getConfig()} 传入（红线 R3）。
 *
 * @author mr.g
 */
@Slf4j
@Component
public class CustomHttpKbRetriever implements KnowledgeRetriever {

    /** 请求方法：GET（其余一律按 POST 处理，默认 POST） */
    private static final String METHOD_GET = "GET";
    /** 片段字段默认名 */
    private static final String DEFAULT_TITLE_FIELD = "title";
    private static final String DEFAULT_CONTENT_FIELD = "content";
    private static final String DEFAULT_SCORE_FIELD = "score";
    /** 承载检索问题的默认参数名 */
    private static final String DEFAULT_QUERY_PARAM = "query";

    @Override
    public KbSourceEnum source() {
        return KbSourceEnum.CUSTOM;
    }

    @Override
    public KbResult retrieve(KbQuery query) {
        SearchConfig sc = query.getConfig();
        if (sc == null || StrUtil.isBlank(sc.getUrl())) {
            throw new KbRetrievalException("自定义检索配置缺失 url");
        }
        boolean isGet = METHOD_GET.equalsIgnoreCase(StrUtil.trim(sc.getMethod()));
        int timeoutMs = (sc.getTimeoutMs() != null && sc.getTimeoutMs() > 0)
                ? sc.getTimeoutMs() : (int) KbConstants.RETRIEVE_TIMEOUT_MS;

        // 请求参数：extraBody 打底 + queryParamName 承载问题（问题覆盖同名固定参数）
        Map<String, Object> params = new LinkedHashMap<>();
        if (Fc.isNotEmpty(sc.getExtraBody())) {
            params.putAll(sc.getExtraBody());
        }
        params.put(StrUtil.blankToDefault(sc.getQueryParamName(), DEFAULT_QUERY_PARAM), query.getQuery());

        HttpRequest request = (isGet ? HttpUtil.createGet(sc.getUrl()) : HttpUtil.createPost(sc.getUrl()))
                .timeout(timeoutMs);
        if (Fc.isNotEmpty(sc.getHeaders())) {
            request.headerMap(sc.getHeaders(), true);          // 含鉴权密钥，仅注入不落日志（R11）
        }
        if (isGet) {
            request.form(params);
        } else {
            request.body(JSONUtil.toJsonStr(params));
        }

        // 超时/连接失败抛 HttpException（RuntimeException）→ 由上游 try/catch fail-open 收敛并计入 error 指标
        HttpResponse response = request.execute();
        int status = response.getStatus();
        if (status < 200 || status >= 300) {
            log.warn("[KB] 自定义检索非 2xx, 返回空结果(fail-open), url={}, status={}", sc.getUrl(), status);
            return new KbResult();
        }
        return parseChunks(response.body(), sc);
    }

    /** 按 resultPath 取片段数组并逐项映射为 KbChunk；解析失败 → 空结果 + warn（fail-open） */
    private KbResult parseChunks(String body, SearchConfig sc) {
        if (StrUtil.isBlank(body)) {
            return new KbResult();
        }
        try {
            JSON json = JSONUtil.parse(body);
            Object node = StrUtil.isBlank(sc.getResultPath()) ? json : JSONUtil.getByPath(json, sc.getResultPath());
            if (Fc.isNull(node)) {
                log.warn("[KB] 自定义检索 resultPath 未命中, 返回空结果, resultPath={}", sc.getResultPath());
                return new KbResult();
            }
            JSONArray array = node instanceof JSONArray ja ? ja : JSONUtil.parseArray(node);
            String titleField = StrUtil.blankToDefault(sc.getTitleField(), DEFAULT_TITLE_FIELD);
            String contentField = StrUtil.blankToDefault(sc.getContentField(), DEFAULT_CONTENT_FIELD);
            String scoreField = StrUtil.blankToDefault(sc.getScoreField(), DEFAULT_SCORE_FIELD);

            List<KbChunk> chunks = new ArrayList<>();
            Double best = null;
            for (Object item : array) {
                if (Fc.isNull(item)) {
                    continue;
                }
                String title;
                String content;
                Double score = null;
                if (item instanceof JSONObject obj) {
                    title = obj.getStr(titleField);
                    content = obj.getStr(contentField);
                    score = obj.getDouble(scoreField);          // 缺字段→null→不做阈值过滤
                } else {
                    // 非对象元素（如纯字符串数组）：整体作为正文，无标题/分数
                    title = null;
                    content = Fc.toStr(item);
                }
                if (StrUtil.isBlank(content)) {
                    continue;                                   // 无正文的片段无 RAG 价值
                }
                chunks.add(new KbChunk().setTitle(title).setContent(content).setScore(score));
                if (score != null && (best == null || score > best)) {
                    best = score;
                }
            }
            return new KbResult().setChunks(chunks).setBestScore(best);
        } catch (Exception e) {
            log.warn("[KB] 自定义检索响应解析失败, 返回空结果(fail-open), resultPath={}==>>{}", sc.getResultPath(), e.getMessage());
            return new KbResult();
        }
    }
}
