package com.qidiangk.smart.aster.realtime.skill.engine;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.aster.constants.OrAndEnum;
import com.qidiangk.smart.aster.constants.SkillRuleTypeEnum;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillConstants;
import com.qidiangk.smart.aster.realtime.skill.dto.RuleDTO;
import com.qidiangk.smart.aster.utils.NumberCompareUtil;
import com.qidiangk.smart.aster.utils.StrMatchUtil;
import com.qidiangk.smart.aster.utils.TimeRangeUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import top.jpower.core.ai.client.ChatClients;
import top.jpower.core.ai.client.JpowerChatOptions;
import top.jpower.core.util.utils.Fc;

import java.time.LocalTime;
import java.util.List;

/**
 * 技能条件引擎：解析 {@link RuleDTO} 触发条件，支持六类规则与 OR/AND 逻辑组合
 * <ul>
 *   <li>MODEL：纯文本模型判定（异步，不阻塞音频流）</li>
 *   <li>FUNCTION：关键词匹配（包含/精准/正则，角色过滤）</li>
 *   <li>ROUND：交互轮次区间 / DURATION：通话时长区间 / TIME：当前时间段</li>
 *   <li>VARIABLE：会话变量比较（支持嵌套 AND/OR）</li>
 * </ul>
 * 变量取值：统一从 {@link TurnContext#getAttributes()} 读取（会话建立期固定变量与运行期写入变量同处一个命名空间）。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillConditionMatcher {

    /** MODEL 规则判定系统提示词（输出固定 JSON，便于结构化解析） */
    private static final String JUDGE_SYSTEM_PROMPT =
            "你是通话规则判定器。根据给定的判定条件与当前对话内容，判断条件是否成立，"
                    + "只输出 JSON：{\"matched\": true} 或 {\"matched\": false}，不要输出其他内容。";

    /** 纯文本模型客户端（意图/判定类任务禁用多模态模型） */
    private final ChatClients chatClients;
    /** 业务线程池：MODEL 判定等耗时操作不得占用模型事件回调线程 */
    private final ThreadPoolTaskExecutor taskExecutor;

    /**
     * 同步确定性匹配：仅评估可即时定论的规则（MODEL 规则视为未命中），
     * 用于 {@code interceptUserText} 等需要立即返回认领结果的拦截点
     */
    public boolean matchSync(RuleDTO rule, TurnContext context) {
        return evaluate(rule, context, false);
    }

    /**
     * 异步匹配：切换业务线程池评估全部规则（含 MODEL 的大模型判定），命中后执行回调
     */
    public void matchAsync(RuleDTO rule, TurnContext context, Runnable onMatched) {
        taskExecutor.execute(() -> {
            try {
                if (evaluate(rule, context, true)) {
                    onMatched.run();
                }
            } catch (Exception e) {
                log.warn("[Skill] 异步条件判定异常==>>{}", e.getMessage());
            }
        });
    }

    /** 条件中是否包含 MODEL 规则（拦截点放行后可据此决定是否异步复核） */
    public boolean containsModelRule(RuleDTO rule) {
        return Fc.notNull(rule) && Fc.isNotEmpty(rule.getRules())
                && rule.getRules().stream().anyMatch(r -> Fc.notNull(r)
                && SkillRuleTypeEnum.MODEL == r.getType());
    }

    // ─────────────────────────── 条件求值 ───────────────────────────

    /**
     * 规则列表求值：无条件（空配置）恒触发；logic 缺省按 AND 处理
     */
    private boolean evaluate(RuleDTO rule, TurnContext context, boolean modelAllowed) {
        if (Fc.isNull(rule) || Fc.isEmpty(rule.getRules())) {
            return true;
        }
        boolean and = rule.getLogic() != OrAndEnum.OR;
        for (RuleDTO.Rule item : rule.getRules()) {
            boolean matched = evalRule(item, context, modelAllowed);
            if (and && !matched) {
                return false;
            }
            if (!and && matched) {
                return true;
            }
        }
        return and;
    }

    private boolean evalRule(RuleDTO.Rule rule, TurnContext context, boolean modelAllowed) {
        if (Fc.isNull(rule) || Fc.isNull(rule.getType())) {
            return false;
        }
        return switch (rule.getType()) {
            case MODEL -> modelAllowed && rule instanceof RuleDTO.Model model && evalModel(model, context);
            case KEYWORD -> rule instanceof RuleDTO.KeyWord keyword && evalKeyword(keyword, context);
            case ROUND -> rule instanceof RuleDTO.TurnCount turnCount && evalTurnCount(turnCount, context);
            case DURATION -> rule instanceof RuleDTO.CallDuration duration && evalDuration(duration, context);
            case TIME -> rule instanceof RuleDTO.Time time && evalTime(time);
            case VARIABLE -> rule instanceof RuleDTO.Variable variable && evalVariable(variable, context);
        };
    }

    // ─────────────────────────── 各类规则实现 ───────────────────────────

    /** MODEL：纯文本大模型判定（调用方须已切换业务线程） */
    private boolean evalModel(RuleDTO.Model model, TurnContext context) {
        if (Fc.isBlank(model.getPrompt())) {
            log.warn("[Skill] MODEL 规则未配置提示词, 视为未命中");
            return false;
        }
        String userText = StrUtil.blankToDefault(context.getUserText(), "（无）");
        String botText = StrUtil.blankToDefault(context.getBotText(), "（无）");
        String question = "判定条件：" + model.getPrompt() + "\n当前对话：\n用户：" + userText + "\nAI：" + botText;
        try {
            JudgeResult result = chatClients.client()
                    .prompt()
                    .options(JpowerChatOptions.builder()
                            .temperature(0.1)
                            .maxTokens(200)
                            .jsonMode()
                            .build())
                    .system(JUDGE_SYSTEM_PROMPT)
                    .user(u -> u.text(question))
                    .call()
                    .entity(JudgeResult.class);
            boolean matched = Fc.notNull(result) && Boolean.TRUE.equals(result.matched());
            log.info("[Skill] MODEL 规则判定完成, matched={}, prompt={}", matched, model.getPrompt());
            return matched;
        } catch (Exception e) {
            log.warn("[Skill] MODEL 规则判定异常, 视为未命中==>>{}", e.getMessage());
            return false;
        }
    }

    /** 模型判定结果 */
    public record JudgeResult(Boolean matched) {
    }

    /**
     * 关键词：按角色列表（user=用户 / ai=AI，为空默认用户）逐一取文本，
     * 匹配前统一去除标点与空白，任一角色文本按匹配方式（0=正则/1=包含/2=精准）命中任一关键词即成立
     */
    private boolean evalKeyword(RuleDTO.KeyWord keyword, TurnContext context) {
        int matchType = Fc.toInt(keyword.getMatchType(), 1);
        // 角色为空时默认检查用户文本
        List<String> roles = Fc.isEmpty(keyword.getRole()) ? List.of("user") : keyword.getRole();
        for (String role : roles) {
            String rawText = "ai".equalsIgnoreCase(role) ? context.getBotText() : context.getUserText();
            if (Fc.isBlank(rawText)) {
                continue;
            }
            // 去标点仅规范化目标文本，正则模式保持正则表达式原始逻辑不变
            String text = StrMatchUtil.normalize(rawText);
            log.debug("[Skill] FUNCTION 关键词匹配, role={}, matchType={}, 去标点文本={}", role, matchType, text);
            if (matchText(text, keyword, matchType)) {
                log.info("[Skill] FUNCTION 关键词命中, role={}, matchType={}, text={}", role, matchType, text);
                return true;
            }
        }
        return false;
    }

    /** 单条文本匹配：按 matchType（0=正则/1=包含/2=精准）判定，text 为已去标点的规范化文本 */
    private boolean matchText(String text, RuleDTO.KeyWord keyword, int matchType) {
        // 正则模式：优先使用独立正则字段，未配置时各关键词按正则处理
        if (matchType == 0) {
            if (Fc.isNotBlank(keyword.getRegex())) {
                return StrMatchUtil.matchRegex(text, keyword.getRegex());
            }
            return Fc.isNotEmpty(keyword.getKeyword())
                    && keyword.getKeyword().stream().anyMatch(k -> StrMatchUtil.matchRegex(text, k));
        }
        if (Fc.isEmpty(keyword.getKeyword())) {
            return false;
        }
        if (matchType == 2) {
            return keyword.getKeyword().stream().anyMatch(k -> Fc.equalsValue(k, text.trim()));
        }
        return keyword.getKeyword().stream().anyMatch(text::contains);
    }

    /** 交互轮次：当前轮次落在任一 [min, max] 区间即成立（边界缺省视为不限） */
    private boolean evalTurnCount(RuleDTO.TurnCount turnCount, TurnContext context) {
        if (Fc.isEmpty(turnCount.getTurns())) {
            return false;
        }
        long turn = context.getTurnSeq().get();
        return turnCount.getTurns().stream().anyMatch(t -> NumberCompareUtil.inRange(turn, t.getMin(), t.getMax()));
    }

    /** 通话时长：已通话分钟数落在 [min, max] 区间即成立（边界缺省视为不限） */
    private boolean evalDuration(RuleDTO.CallDuration duration, TurnContext context) {
        long callStartMs = resolveCallStartMs(context);
        long elapsedMinutes = (System.currentTimeMillis() - callStartMs) / 60000;
        return NumberCompareUtil.inRange(elapsedMinutes, duration.getMin(), duration.getMax());
    }

    /** 当前时间：遍历时间槽，命中任一区间即成立（OR）；时间槽为空或全部未命中返回 false */
    private boolean evalTime(RuleDTO.Time time) {
        List<RuleDTO.Time.TimeSlot> timeSlots = time.getTimeSlots();
        if (Fc.isEmpty(timeSlots)) {
            log.warn("[Skill] TIME 规则未配置时间槽, 视为未命中");
            return false;
        }
        LocalTime now = LocalTime.now();
        for (RuleDTO.Time.TimeSlot slot : timeSlots) {
            if (matchTimeSlot(now, slot)) {
                log.info("[Skill] TIME 规则命中, now={}, slot={}~{}", now, slot.getStart(), slot.getEnd());
                return true;
            }
        }
        log.debug("[Skill] TIME 规则全部时间槽未命中, now={}, slotCount={}", now, timeSlots.size());
        return false;
    }

    /**
     * 单个时间槽判定：闭区间，start 大于 end 视为跨零点区间（如 22:00 ~ 06:00）；
     * 槽位缺失、起止为空或格式非法时记日志并视为未命中，由上层跳过继续下一槽
     */
    private boolean matchTimeSlot(LocalTime now, RuleDTO.Time.TimeSlot slot) {
        if (Fc.isNull(slot)) {
            return false;
        }
        LocalTime start = TimeRangeUtil.parseTime(slot.getStart());
        LocalTime end = TimeRangeUtil.parseTime(slot.getEnd());
        boolean matched = TimeRangeUtil.isInTimeRange(now, start, end);
        log.debug("[Skill] TIME 时间槽判定, start={}, end={}, now={}, matched={}", start, end, now, matched);
        return matched;
    }

    /** 变量判断：条件间按 logic 组合，条件可嵌套（Condition 继承 Variable 支持递归） */
    private boolean evalVariable(RuleDTO.Variable variable, TurnContext context) {
        List<RuleDTO.Variable.Condition> conditions = variable.getConditions();
        if (Fc.isEmpty(conditions)) {
            return true;
        }
        boolean and = variable.getLogic() != OrAndEnum.OR;
        for (RuleDTO.Variable.Condition condition : conditions) {
            boolean matched = evalCondition(condition, context);
            if (and && !matched) {
                return false;
            }
            if (!and && matched) {
                return true;
            }
        }
        return and;
    }

    private boolean evalCondition(RuleDTO.Variable.Condition condition, TurnContext context) {
        if (Fc.isNull(condition)) {
            return false;
        }
        // 嵌套条件组（Condition 继承 Variable，自带 logic + conditions）
        if (Fc.isNotEmpty(condition.getConditions())) {
            return evalVariable(condition, context);
        }
        Object actual = resolveVariable(condition.getVariableName(), context);
        String operator = StrUtil.blankToDefault(condition.getOperator(), "=");
        String expected = condition.getVariableValue();
        return switch (operator) {
            case "exist" -> Fc.notNull(actual);
            case "not exist" -> Fc.isNull(actual);
            case "!=" -> !NumberCompareUtil.equalsValue(actual, expected);
            case ">" -> NumberCompareUtil.compare(actual, expected) > 0;
            case ">=" -> NumberCompareUtil.compare(actual, expected) >= 0;
            case "<" -> {
                int cmp = NumberCompareUtil.compare(actual, expected);
                yield cmp < 0 && cmp != Integer.MIN_VALUE;
            }
            case "<=" -> {
                int cmp = NumberCompareUtil.compare(actual, expected);
                yield cmp <= 0 && cmp != Integer.MIN_VALUE;
            }
            default -> NumberCompareUtil.equalsValue(actual, expected);
        };
    }

    /** 通话开始时间戳：框架在会话创建时注入上下文属性，缺失时兜底取当前时刻 */
    private long resolveCallStartMs(TurnContext context) {
        Object value = context.attr(SkillConstants.ATTR_CALL_START_MS);
        return Fc.isNull(value) ? System.currentTimeMillis() : Fc.toLong(value);
    }

    /** 变量取值：统一从会话上下文属性读取（会话建立期固定变量与运行期写入变量同处一个命名空间） */
    private Object resolveVariable(String name, TurnContext context) {
        if (Fc.isBlank(name) || Fc.isNull(context)) {
            return null;
        }
        return context.attr(name);
    }
}
