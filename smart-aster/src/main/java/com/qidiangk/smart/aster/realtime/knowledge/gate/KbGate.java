package com.qidiangk.smart.aster.realtime.knowledge.gate;

import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.knowledge.dto.KbTriggerConfig;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbConstants;
import com.qidiangk.smart.aster.utils.StrMatchUtil;
import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 知识库门控（无状态单例，L0–L6 纯内存判定）。
 * <br/>
 * 红线 R1：全程纯内存字符串/数值判定，禁 LLM/HTTP/embedding —— 门控跑在 control（模型事件）线程，
 * 任何阻塞都会拖垮音频投喂与打断检测；语义相似度只在异步检索后由 similarity 阈值把关。
 * <br/>
 * 无状态（红线 R3/R4）：不持有任何会话/轮次字段，跨轮状态一律经 {@link TurnContext#attr} 读写；
 * 仅复用无状态字符串工具 {@link StrMatchUtil}（{@code @UtilityClass}，静态调用，不算业务耦合）。
 *
 * @author mr.g
 */
@Component
public class KbGate {

    /**
     * 会话级预过滤（每轮一次）：L2 实质性（过短/寒暄确认/纯数字标点）+ L1 冷却/去重。
     *
     * @return true 通过预过滤，进入 per-KB 门控；false 直接跳过本轮检索
     */
    public boolean passSessionPrefilter(TurnContext ctx, String text) {
        if (Fc.isBlank(text)) {
            return false;
        }
        String norm = StrMatchUtil.normalize(text);
        if (norm.length() < KbConstants.DEFAULT_MIN_LENGTH) {
            return false;                                                    // L2 过短
        }
        if (KbConstants.DEFAULT_STOPWORDS.stream().anyMatch(norm::equals)) {
            return false;                                                    // L2 寒暄/确认
        }
        if (isAllDigitsOrPunct(norm)) {
            return false;                                                    // L2 纯数字/标点（如纯号码/序号）
        }
        long seq = ctx.getTurnSeq().get();
        Long last = ctx.attr(KbConstants.ATTR_LAST_TURN);
        if (last != null && seq - last < KbConstants.DEFAULT_COOLDOWN_TURNS) {
            return false;                                                    // L1 冷却：相邻轮不重复检索
        }
        String lastQuery = ctx.attr(KbConstants.ATTR_LAST_QUERY);
        return lastQuery == null || !lastQuery.equals(norm);                 // L1 去重：与上轮同问不重检
    }

    /**
     * per-KB 门控：L6 排除项 + L4 轮次窗口 + L3 求知信号（关键词/疑问词按 logic 组合）。
     *
     * @return true 命中本库，纳入并行检索
     */
    public boolean matchKb(KbTriggerConfig cfg, TurnContext ctx, String text) {
        if (Fc.isNull(cfg)) {
            return false;
        }
        String norm = StrMatchUtil.normalize(text);
        if (hitAny(cfg.getExcludePatterns(), norm)) {
            return false;                                                    // L6 排除项优先（如“转人工/投诉”）
        }
        long seq = ctx.getTurnSeq().get();
        if (cfg.getTurnMin() != null && seq < cfg.getTurnMin()) {
            return false;                                                    // L4 轮次窗口下界
        }
        if (cfg.getTurnMax() != null && seq > cfg.getTurnMax()) {
            return false;                                                    // L4 轮次窗口上界
        }
        boolean kw = hitAny(cfg.getKeywords(), norm);                        // L3 领域关键词
        boolean qm = hitAny(cfg.getQuestionMarkers(), norm);                 // L3 疑问词
        return switch (Fc.toStr(cfg.getLogic(), "OR").toUpperCase()) {
            case "AND" -> kw && qm;
            case "KEYWORD_ONLY" -> kw;
            default -> kw || qm;                                             // OR：召回优先，误放由 similarity 阈值兜底
        };
    }

    /** 任一模式（归一化后）作为子串命中即 true；空模式列表返回 false */
    private boolean hitAny(List<String> patterns, String norm) {
        return Fc.isNotEmpty(patterns) && patterns.stream()
                .filter(Fc::isNotBlank)
                .anyMatch(p -> norm.contains(StrMatchUtil.normalize(p)));
    }

    /** L2 实质性：归一化后不含任何字母（拉丁或汉字）即视为纯数字/符号，无检索价值 */
    private boolean isAllDigitsOrPunct(String norm) {
        return Fc.isNotBlank(norm) && norm.chars().noneMatch(Character::isLetter);
    }
}
