package com.qidiangk.smart.aster.realtime.knowledge.handler;

import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.constants.SearchModeEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.aster.realtime.function.FunctionCallResult;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbPrompt;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 通道 T：知识库工具处理器（会话级 per-KB 实例，模型读 description 自主决定何时调用）。
 * <br/>
 * 与通道 I 的差异：触发者是模型（非门控）；指代消解由模型自己把 query 参数补全（天然、免费）；
 * 注入方式是 {@code submitFunctionResult(triggerResponse=true)}（非 hold+instruct）。
 * <br/>
 * 无状态铁律（红线 R3）：{@code kb}/{@code retrieverFactory} 均 final；handle 运行在模型事件线程，
 * 检索切 {@link ThreadUtil} 业务线程（红线 R2）；回调必须且仅一次。<b>命中/未命中/异常一律
 * {@code success(...).setTriggerResponse(true)}</b>——未命中或失败也回传提示让模型用自身能力自然作答，
 * 绝不让模型干等（fail-open，红线 R6）。
 *
 * @author mr.g
 */
@Slf4j
public class KnowledgeBaseFunctionHandler implements FunctionCallHandler {

    /** 本工具绑定的知识库（含 code/description/检索配置，final） */
    private final AgentKnowledgeDO kb;
    private final KbRetrieverFactory retrieverFactory;

    public KnowledgeBaseFunctionHandler(AgentKnowledgeDO kb, KbRetrieverFactory retrieverFactory) {
        this.kb = kb;
        this.retrieverFactory = retrieverFactory;
    }

    /** 工具定义：name=code（模型路由键）；description=知识库描述（模型判定"何时调用"的唯一依据） */
    @Override
    public Map<String, Object> toolDefinition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");
        params.put("properties", Map.of("query", Map.of(
                "type", "string",
                "description", "要检索的用户问题；请补全指代（如把“这个”替换为上文的具体对象）后再传入")));
        params.put("required", List.of("query"));

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("name", kb.getCode());
        tool.put("description", kb.getDescription());
        tool.put("parameters", params);
        return tool;
    }

    @Override
    public boolean supports(FunctionCallRequest request) {
        return kb.getCode().equals(request.getName());
    }

    @Override
    public void handle(FunctionCallRequest request, TurnContext context, Consumer<FunctionCallResult> callback) {
        String callId = request.getCallId();
        ThreadUtil.execAsync(() -> {                        // handle 运行在模型事件线程，检索须切业务线程
            String query = null;
            try {
                query = extractQuery(request.getArguments());
                if (Fc.isBlank(query)) {
                    callback.accept(FunctionCallResult.success(callId, KbPrompt.noQuery()));
                    return;
                }
                KbResult r = retrieverFactory.get(KbSourceEnum.of(kb.getSource()))
                        .retrieve(new KbQuery()
                        .setQuery(query).setTopK(kb.getTopNumber())
                        .setSimilarity(kb.getSimilarity()).setMode(SearchModeEnum.of(kb.getSearchMode()))
                        .setConfig(kb.getSearchConfig()));
                // 命中：回传增强片段；未命中：回传"未找到"提示——两者 triggerResponse=true 让模型基于片段/自身能力组织话术
                String output = r.hit(kb.getSimilarity())
                        ? KbPrompt.toolOutput(KbResult.filterByScore(r.getChunks(), kb.getSimilarity()), query)
                        : KbPrompt.noHit(query);
                callback.accept(FunctionCallResult.success(callId, output).setTriggerResponse(true));
            } catch (Exception e) {
                log.warn("[KB] 工具检索异常(fail-open), code={}, callId={}==>>{}", kb.getCode(), callId, e.getMessage());
                // 异常也 triggerResponse=true → 模型自答，绝不让模型干等
                callback.accept(FunctionCallResult.success(callId, KbPrompt.noHit(query)).setTriggerResponse(true));
            }
        });
    }

    /** 从模型入参 JSON 解析检索问题 query（空/非法 JSON → null，由调用方回传 noQuery 提示驱动模型补全） */
    private String extractQuery(String arguments) {
        if (Fc.isBlank(arguments)) {
            return null;
        }
        try {
            JSONObject args = JSONUtil.parseObj(arguments);
            return args.getStr("query");
        } catch (Exception e) {
            log.warn("[KB] 工具入参解析失败, code={}==>>{}", kb.getCode(), e.getMessage());
            return null;
        }
    }
}
