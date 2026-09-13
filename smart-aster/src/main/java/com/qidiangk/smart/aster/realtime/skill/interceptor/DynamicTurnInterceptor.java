package com.qidiangk.smart.aster.realtime.skill.interceptor;

import com.qidiangk.smart.aster.constants.SkillHookPointEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeSpeaker;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.skill.engine.SkillActionExecutor;
import com.qidiangk.smart.aster.realtime.skill.engine.SkillConditionMatcher;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

/**
 * 数据库驱动型拦截器技能（一条 {@link AgentSkillDO} 拦截器型记录对应一个实例）
 * <br/>
 * 按 {@link AgentSkillDO#getHookPoint()} 将技能挂载到对应钩子点，条件命中后交由
 * {@link SkillActionExecutor} 执行配置动作；确定性拦截点 {@code interceptUserText} 的认领规则见其方法说明。
 *
 * @author mr.g
 */
@Slf4j
@RequiredArgsConstructor
public class DynamicTurnInterceptor implements RealtimeTurnInterceptor {

    /** 本实例绑定的技能记录（会话级独占，不共享可变状态） */
    private final AgentSkillDO skill;
    private final SkillConditionMatcher matcher;
    private final SkillActionExecutor executor;

    /** 链内执行顺序：按技能记录 orderNo 升序 */
    @Override
    public int order() {
        return Fc.toInt(skill.getOrderNo(), 0);
    }

    @Override
    public void onSessionStart(TurnContext context) {
        fire(SkillHookPointEnum.ON_SESSION_START, context);
    }

    /**
     * 用户转写确定性拦截：同步规则命中且动作含播报/终结类时认领本句话（压制模型自动应答），纯旁路动作放行；
     * 含 MODEL 规则时无法即时定论，请求音频保持窗口后异步复核，命中丢弃缓冲播技能音频，超时/未命中释放缓冲正常播放。
     */
    @Override
    public boolean interceptUserText(TurnContext context) {
        if (SkillHookPointEnum.INTERCEPT_USER_TEXT != skill.getHookPoint()) {
            return false;
        }
        if (matcher.containsModelRule(skill.getConditionJson())) {
            // 异步判定期间请求音频保持：窗口内模型音频缓冲不投喂，待判定结果决定丢弃或释放
            RealtimeSpeaker speaker = context.getSpeaker();
            if (Fc.notNull(speaker)) {
                speaker.requestAudioHold(SkillConstants.MODEL_RULE_HOLD_MS);
            }
            matcher.matchAsync(skill.getConditionJson(), context, () -> execute(context));
            return false;
        }
        if (matcher.matchSync(skill.getConditionJson(), context)) {
            // 播报/终结类动作才认领本句话（取消模型自动应答）；纯旁路动作放行
            boolean claim = SkillActionExecutor.shouldClaimTurn(skill.getActionJson());
            if (claim) {
                log.info("[Skill] 拦截器技能[{}]认领本句话, channel={}", skill.getSkillName(), context.getChannelName());
            }
            execute(context);
            return claim;
        }
        return false;
    }

    @Override
    public void beforeTurn(TurnContext context) {
        fire(SkillHookPointEnum.BEFORE_TURN, context);
    }

    @Override
    public void afterTurn(TurnContext context) {
        fire(SkillHookPointEnum.AFTER_TURN, context);
    }

    @Override
    public void onSessionEnd(TurnContext context) {
        fire(SkillHookPointEnum.ON_SESSION_END, context);
    }

    // ─────────────────────────── 内部支撑 ───────────────────────────

    /** 挂载点匹配后异步评估条件（含 MODEL 的大模型判定），命中执行动作 */
    private void fire(SkillHookPointEnum hookPoint, TurnContext context) {
        if (hookPoint != skill.getHookPoint()) {
            return;
        }
        matcher.matchAsync(skill.getConditionJson(), context, () -> execute(context));
    }

    private void execute(TurnContext context) {
        executor.execute(skill.getActionJson(), context, skill.getHookPoint());
    }
}
