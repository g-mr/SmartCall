package com.qidiangk.smart.aster.realtime.knowledge;

import com.qidiangk.smart.aster.constants.KbTriggerTypeEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.knowledge.gate.KbGate;
import com.qidiangk.smart.aster.realtime.knowledge.handler.KnowledgeBaseFunctionHandler;
import com.qidiangk.smart.aster.realtime.knowledge.interceptor.KnowledgeBaseTurnInterceptor;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * 知识库装配器：把某 agent 的 KB 记录拆成"通道 I 单拦截器 + 通道 T 每库一工具"，与 skill 系统平行解耦。
 * <br/>
 * 会话级装配（对标 {@code SkillRegistry.sessionSkills}），全局单例、无会话状态；
 * 空列表返回 {@link KbBundle#EMPTY}，未配 KB 的 agent 行为与现状完全一致（不进链、不下发工具）。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeBaseRegistry {

    /** KB 拦截器在链中的固定次序：排在所有 skill 拦截器之后（skill 优先认领） */
    public static final int KB_INTERCEPTOR_ORDER = 9000;

    private final KbRetrieverFactory retrieverFactory;
    /** 无状态门控 */
    private final KbGate gate;
    /** 通道 I 多库并行检索执行器（虚拟线程，全局共享）；容器内唯一的 ExecutorService Bean，按类型注入 */
    private final ExecutorService kbRetrievalExecutor;

    /**
     * 会话级装配：把该 agent 的 KB 记录拆成"通道 I 单拦截器 + 通道 T 每库一工具"。
     *
     * @param kbList 已按 agentId+enabled 查出的知识库记录（组合根传入，运行期不再查库）
     * @return 会话独占的装配结果（拦截器链 + 处理器列表）
     */
    public KbBundle sessionKnowledge(List<AgentKnowledgeDO> kbList) {
        if (Fc.isEmpty(kbList)) {
            return KbBundle.EMPTY;
        }
        List<RealtimeTurnInterceptor> interceptors = new ArrayList<>();
        List<FunctionCallHandler> handlers = new ArrayList<>();

        // 通道 I：所有 interceptor-KB 收进【一个】拦截器（内部 per-KB 门控 + 并行检索 + 合并注入）
        List<AgentKnowledgeDO> interceptorKbs = kbList.stream()
                .filter(k -> KbTriggerTypeEnum.INTERCEPTOR == k.getTriggerType())
                .filter(k -> {
                    boolean hasCfg = Fc.notNull(k.getTriggerConfig());
                    if (!hasCfg) {
                        log.warn("[KB] interceptor 知识库缺门控配置(triggerConfig), 跳过, kbId={}, name={}", k.getId(), k.getName());
                    }
                    return hasCfg;
                })
                .toList();
        if (Fc.isNotEmpty(interceptorKbs)) {
            interceptors.add(new KnowledgeBaseTurnInterceptor(interceptorKbs, retrieverFactory, gate, kbRetrievalExecutor));
        }

        // 通道 T：每个 function-KB 一个工具（各自 code/description，模型自主选）
        kbList.stream()
                .filter(k -> KbTriggerTypeEnum.FUNCTION == k.getTriggerType())
                .forEach(k -> {
                    if (Fc.isBlank(k.getCode())) {                           // function 触发 code 必填（工具路由键）
                        log.warn("[KB] function 知识库缺 code(工具路由键), 跳过, kbId={}, name={}", k.getId(), k.getName());
                        return;
                    }
                    handlers.add(new KnowledgeBaseFunctionHandler(k, retrieverFactory));
                });

        log.info("[KB] 会话级知识库装配完成, 通道I拦截器={}个(合并{}库), 通道T工具={}个",
                interceptors.size(), interceptorKbs.size(), handlers.size());
        return new KbBundle(interceptors, handlers);
    }
}
