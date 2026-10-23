package com.qidiangk.smart.aster.realtime.knowledge.utils;

import java.util.List;

/**
 * 知识库检索（KB-RAG）运行时常量与默认值。
 * <br/>
 * 时序关系：{@code RETRIEVE_TIMEOUT_MS < HOLD_MS}，确保检索超时后仍有时间 instruct；
 * 若检索在 hold 内未回，hold 到期释放模型原音频（fail-open），迟到结果被陈旧守卫丢弃。
 *
 * @author mr.g
 */
public interface KbConstants {

    // ── attributes 键（kb: 前缀，避让框架 skill: 前缀）──
    /** 上次检索命中的 turnSeq（冷却用） */
    String ATTR_LAST_TURN = "kb:lastTurn";
    /** 上次检索的归一化 query（去重用） */
    String ATTR_LAST_QUERY = "kb:lastQuery";

    // ── 通道 I 时序 ──
    /** 音频保持窗口（≈三方检索 P95 + 余量，按压测调优） */
    long HOLD_MS = 1500L;
    /** 并行检索整体等待上限（双保险，须 < HOLD_MS） */
    long RETRIEVE_TIMEOUT_MS = 1200L;

    // ── 门控默认（KbTriggerConfig 未配时兜底）──
    /** 最短实质长度 */
    int DEFAULT_MIN_LENGTH = 4;
    /** 相邻轮不重复检索 */
    int DEFAULT_COOLDOWN_TURNS = 1;
    /** 默认寒暄/确认停用词 */
    List<String> DEFAULT_STOPWORDS = List.of("嗯", "哦", "好", "好的", "对", "是", "行", "不用了", "没有", "谢谢", "再见");

    // ── 注入 ──
    /** instruct 不支持时退化朗读的安全兜底话术 */
    String FALLBACK_TEXT = "这个问题我帮您确认一下，请稍等。";
    /** 多库合并后注入片段总量上限（控 token/防 lost-in-the-middle） */
    int MAX_MERGED_CHUNKS = 6;
    /** 增强模板拼接后字符上限（对齐 MaxKB max_paragraph_char_number） */
    int MAX_CONTEXT_CHARS = 5000;
    /** 上下文化检索问题的字符上限（窗口拼接后截断） */
    int MAX_QUERY_CHARS = 500;
}
