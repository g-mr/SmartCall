package com.qidiangk.smart.aster.realtime.skill;

import com.qidiangk.smart.aster.constants.SkillActionTypeEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.smart.aster.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.skill.engine.SkillActionExecutor;
import com.qidiangk.smart.aster.realtime.skill.engine.SkillConditionMatcher;
import com.qidiangk.smart.aster.realtime.skill.handler.DynamicFunctionHandler;
import com.qidiangk.smart.aster.realtime.skill.interceptor.DynamicTurnInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 技能注册表（全局单例，代码即技能目录）
 * <br/>
 * 启动时由 Spring 自动收集容器内全部 {@link FunctionCallHandler} / {@link RealtimeTurnInterceptor} 实现，
 * 职责：
 * <ul>
 *   <li>聚合全部处理器的 {@link FunctionCallHandler#toolDefinition()} 为下发模型的工具列表</li>
 *   <li>提供按 {@link RealtimeTurnInterceptor#order()} 升序的拦截器链</li>
 *   <li>提供工具调用处理器列表（会话内按 {@code supports} 路由）</li>
 *   <li>提供会话级技能装配能力（{@link #sessionSkills}）：
 *       全局编码技能 + 按智能体从数据库加载的技能记录（拦截器型转 {@link DynamicTurnInterceptor}、
 *       工具型统一转 {@link DynamicFunctionHandler}，动作执行统一委托 {@link SkillActionExecutor}），
 *       全局注册表本身不被修改，技能隔离到会话维度</li>
 * </ul>
 * 新增全局技能 = 新增一个实现类（标注 {@code @Component}），零配置自动生效；
 * 无任何实现时各列表均为空，会话照常运行。
 *
 * @author mr.g
 */
@Slf4j
@Component
public class SkillRegistry {

    /** 工具调用处理器（模型推断型技能，全局） */
    private final List<FunctionCallHandler> handlers;

    /** 轮次拦截器链（编码型技能，已按 order 升序） */
    private final List<RealtimeTurnInterceptor> interceptors;

    /** 聚合后的工具定义（会话建立时下发模型） */
    private final List<Map<String, Object>> tools;

    /** 条件引擎（数据库技能的触发条件判定） */
    private final SkillConditionMatcher matcher;

    /** 动作执行器（数据库技能命中后的动作执行） */
    private final SkillActionExecutor executor;

    public SkillRegistry(List<FunctionCallHandler> handlers, List<RealtimeTurnInterceptor> interceptors,
                         SkillConditionMatcher matcher, SkillActionExecutor executor) {
        this.handlers = handlers;
        this.interceptors = interceptors.stream()
                .sorted(Comparator.comparingInt(RealtimeTurnInterceptor::order))
                .toList();
        this.tools = toolDefinitions(handlers);
        this.matcher = matcher;
        this.executor = executor;
        log.info("[Skill] 技能注册表初始化完成, 工具处理器={}个, 拦截器={}个, 下发工具={}个",
                handlers.size(), interceptors.size(), tools.size());
    }

    /**
     * 会话级技能装配：全局编码技能 + 当前智能体数据库技能记录
     * <br/>
     * 拦截器型（{@code INTERCEPTOR}）按挂载点转换为 {@link DynamicTurnInterceptor}，
     * 与全局拦截器合并后按 {@code order} 升序；工具型（{@code FUNCTION}）统一转换为
     * {@link DynamicFunctionHandler}（HTTP 三方调用/挂机/转人工/播报等动作执行统一委托
     * {@link SkillActionExecutor}，注册期仅对 HTTP 动作做接口地址前置校验）。
     * 未启用、配置不完整（拦截器型缺挂载点 / 工具型缺有效动作配置）的记录跳过并告警；
     * 空列表时行为与无技能完全一致。全局注册表不受影响。
     * <br/>
     * 会话变量（来电号码/通话ID/动态变量等）统一由会话创建时注入 {@link TurnContext#getAttributes()}，
     * 装配出的处理器/拦截器运行期从上下文属性取值。
     *
     * @param agentSkills 按智能体查询出的技能记录（可为空）
     * @return 会话独占的装配结果（拦截器链 + 处理器列表）
     */
    public Bundle sessionSkills(List<AgentSkillDO> agentSkills) {
        // 无配置不执行：空列表时直接复用全局链
        if (Fc.isEmpty(agentSkills)) {
            return new Bundle(interceptors, handlers);
        }
        List<RealtimeTurnInterceptor> skillInterceptors = new ArrayList<>();
        List<FunctionCallHandler> skillHandlers = new ArrayList<>();
        for (AgentSkillDO skill : agentSkills) {
            if (Fc.isNull(skill) || !Boolean.TRUE.equals(skill.getEnabled()) || Fc.isNull(skill.getSkillType())) {
                continue;
            }
            switch (skill.getSkillType()) {
                case INTERCEPTOR -> {
                    if (Fc.isNull(skill.getHookPoint())) {
                        log.warn("[Skill] 拦截器型技能[{}]未配置挂载点, 已跳过", skill.getSkillName());
                        continue;
                    }
                    skillInterceptors.add(new DynamicTurnInterceptor(skill, matcher, executor));
                }
                case FUNCTION -> {
                    if (Fc.isNull(skill.getActionJson()) || Fc.isNull(skill.getActionJson().getType())) {
                        log.warn("[Skill] 工具型技能[{}]动作配置缺失, 已跳过", skill.getSkillName());
                        continue;
                    }
                    // HTTP 工具必须有可用的三方接口地址，否则模型调用必然失败（注册期前置校验优于运行期失败）
                    if (SkillActionTypeEnum.HTTP == skill.getActionJson().getType()
                            && (Fc.isNull(skill.getActionJson().getHttp())
                                    || Fc.isBlank(skill.getActionJson().getHttp().getUrl()))) {
                        log.warn("[Skill] 工具型技能[{}]未配置三方接口地址, 已跳过", skill.getSkillName());
                        continue;
                    }
                    // HTTP 三方调用与纯动作（挂机/转人工/播报等）统一处理器，动作执行统一委托动作执行器
                    skillHandlers.add(new DynamicFunctionHandler(skill, executor));
                }
                default -> log.warn("[Skill] 未知技能类型[{}], 技能[{}]已跳过",
                        skill.getSkillType(), skill.getSkillName());
            }
        }
        if (skillInterceptors.isEmpty() && skillHandlers.isEmpty()) {
            return new Bundle(interceptors, handlers);
        }
        // 合并（不修改全局列表）：拦截器按 order 升序重排（全局与技能混排）
        List<RealtimeTurnInterceptor> mergedInterceptors =
                new ArrayList<>(interceptors.size() + skillInterceptors.size());
        mergedInterceptors.addAll(interceptors);
        mergedInterceptors.addAll(skillInterceptors);
        mergedInterceptors.sort(Comparator.comparingInt(RealtimeTurnInterceptor::order));

        List<FunctionCallHandler> mergedHandlers = new ArrayList<>(handlers.size() + skillHandlers.size());
        mergedHandlers.addAll(handlers);
        mergedHandlers.addAll(skillHandlers);

        log.info("[Skill] 会话级技能装配完成, 拦截器型={}个, 工具型={}个",
                skillInterceptors.size(), skillHandlers.size());
        return new Bundle(mergedInterceptors, mergedHandlers);
    }

    /** 聚合处理器列表的工具定义（过滤不对外暴露工具的实现，返回 null 者跳过） */
    public static List<Map<String, Object>> toolDefinitions(List<FunctionCallHandler> handlers) {
        return handlers.stream()
                .map(FunctionCallHandler::toolDefinition)
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * 会话级技能装配结果（会话独占，全局注册表不受影响）
     *
     * @param interceptors 合并后的拦截器链（全局编码技能 + 数据库拦截器型技能，已按 order 升序）
     * @param handlers     合并后的工具处理器列表（全局编码技能 + 数据库工具型技能，按 supports 路由）
     */
    public record Bundle(List<RealtimeTurnInterceptor> interceptors, List<FunctionCallHandler> handlers) {

        /** 下发模型的工具定义（全局 + 会话合并，无工具时为空列表） */
        public List<Map<String, Object>> tools() {
            return toolDefinitions(handlers);
        }
    }
}
