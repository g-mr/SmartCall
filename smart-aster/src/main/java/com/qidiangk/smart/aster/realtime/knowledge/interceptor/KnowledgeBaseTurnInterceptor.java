package com.qidiangk.smart.aster.realtime.knowledge.interceptor;

import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.StrUtil;
import com.qidiangk.smart.aster.constants.KbSourceEnum;
import com.qidiangk.smart.aster.constants.SearchModeEnum;
import com.qidiangk.smart.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeSpeaker;
import com.qidiangk.smart.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.aster.realtime.intercept.TurnContext;
import com.qidiangk.smart.aster.realtime.knowledge.KnowledgeBaseRegistry;
import com.qidiangk.smart.aster.realtime.knowledge.gate.KbGate;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbChunk;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbQuery;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbResult;
import com.qidiangk.smart.aster.realtime.knowledge.retriever.KbRetrieverFactory;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbConstants;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbMetrics;
import com.qidiangk.smart.aster.realtime.knowledge.utils.KbPrompt;
import com.qidiangk.smart.aster.utils.StrMatchUtil;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 通道 I：知识库轮次拦截器（会话级实例，内含多库并行检索 + 合并注入）。
 * <br/>
 * 机制：<b>恒不认领（{@code return false}）+ {@code requestAudioHold} + 异步检索 + 命中则 {@code instruct}</b>（红线 R7）。
 * 放行让模型先自动应答（音频被 hold 缓冲），异步检索回来后决定——命中则 instruct（会话内部压制原应答、丢弃 hold 音频），
 * 未命中/超时/陈旧则 hold 到期释放、模型原音频正常播（天然 fail-open，绝不因 KB 造成死寂，红线 R6）。
 * <br/>
 * 无状态铁律（红线 R3/R4）：不持有任何 per-turn 可变字段；{@code kbs} 为 final 不可变快照；跨轮状态一律进
 * {@link TurnContext#attr}（{@code kb:} 前缀）；{@code context} 作为 effectively-final 参数被异步闭包捕获。
 *
 * @author mr.g
 */
@Slf4j
public class KnowledgeBaseTurnInterceptor implements RealtimeTurnInterceptor {

    /** 本会话命中的 interceptor-KB 快照（final、不可变，跨线程安全） */
    private final List<AgentKnowledgeDO> kbs;
    private final KbRetrieverFactory retrieverFactory;
    private final KbGate gate;
    /** 并行检索执行器（虚拟线程，全局共享）：final 不可变基础设施，非 per-turn 状态，不违反 R3 */
    private final ExecutorService kbExecutor;

    public KnowledgeBaseTurnInterceptor(List<AgentKnowledgeDO> kbs,
                                        KbRetrieverFactory retrieverFactory,
                                        KbGate gate,
                                        ExecutorService kbExecutor) {
        this.kbs = List.copyOf(kbs);
        this.retrieverFactory = retrieverFactory;
        this.gate = gate;
        this.kbExecutor = kbExecutor;
    }

    @Override
    public int order() {
        return KnowledgeBaseRegistry.KB_INTERCEPTOR_ORDER;
    }

    @Override
    public void onSessionStart(TurnContext context) {
        // 初始化会话级 KB 状态（kb: 前缀，避让框架 skill: 前缀）；-1 确保首轮不被冷却拦截
        context.attr(KbConstants.ATTR_LAST_TURN, -1L);
    }

    /**
     * 用户转写确定性拦截点：门控命中则请求音频保持 + 切业务线程异步检索，<b>恒不认领</b>（放行模型自答作为兜底）。
     * <br/>
     * 运行在模型事件线程，仅做纯内存门控（红线 R1）；检索一律切离事件线程——外层 {@link ThreadUtil} 派发、
     * 内层虚拟线程执行器 {@code invokeAll} 并行（红线 R2）。
     */
    @Override
    public boolean interceptUserText(TurnContext context) {
        String userText = context.getUserText();

        // ── 会话级预过滤（每轮一次，纯内存）：寒暄/确认/纯数字/过短/冷却/去重 → 不检索 ──
        if (!gate.passSessionPrefilter(context, userText)) {
            return false;
        }

        // ── per-KB 门控：筛出本句命中的库（纯内存）──
        List<AgentKnowledgeDO> hit = kbs.stream()
                .filter(kb -> gate.matchKb(kb.getTriggerConfig(), context, userText))
                .toList();
        if (hit.isEmpty()) {
            return false;                                                    // 无库命中 → 放行，模型正常自答
        }

        // ── 命中：请求音频保持 + 切业务线程异步检索（绝不认领）──
        RealtimeSpeaker speaker = context.getSpeaker();
        if (Fc.isNull(speaker)) {
            return false;                                                    // 无播报句柄无法注入 → 放行（fail-open）
        }
        long seq = context.getTurnSeq().get();                               // 陈旧守卫锚点
        speaker.requestAudioHold(KbConstants.HOLD_MS);
        ThreadUtil.execAsync(() -> retrieveAndInject(context, hit, userText, seq));
        return false;
    }

    // ─────────────────────────── 异步检索 + 合并 + 注入 ───────────────────────────

    /** 异步：窗口化 query → 并行检索 → 去重封顶 → 陈旧/打断守卫 → 命中 instruct（全程 fail-open） */
    private void retrieveAndInject(TurnContext context, List<AgentKnowledgeDO> hit, String userText, long seq) {
        try {
            String query = buildContextualQuery(context, userText);          // 窗口化拼接消解指代（不上 LLM）
            List<KbChunk> merged = dedupAndCap(parallelRetrieve(hit, query));

            // ── 陈旧/打断守卫：用户已开新句或本轮被打断 → 丢弃，不注入（红线 R5）──
            if (context.getTurnSeq().get() != seq || context.isInterrupted()) {
                KbMetrics.staleDropped();                                    // hold 超时自动释放，模型原音频继续
                return;
            }
            if (Fc.isEmpty(merged)) {
                KbMetrics.miss();                                            // fail-open：无命中→不注入→hold 释放→模型自答
                return;
            }
            // ── 命中：增强模板 → 指令驱动模型基于片段组织话术 ──
            context.getSpeaker().instruct(KbPrompt.augment(merged, userText), KbConstants.FALLBACK_TEXT);
            context.attr(KbConstants.ATTR_LAST_TURN, seq);                   // 记录本轮已检索（冷却用）
            context.attr(KbConstants.ATTR_LAST_QUERY, StrMatchUtil.normalize(userText));  // 记录归一化用户问（去重用）
            KbMetrics.hit();
            log.info("[KB] 命中并注入, channel={}, turnSeq={}, 命中库数={}, 片段数={}",
                    context.getChannelName(), seq, hit.size(), merged.size());
        } catch (Exception e) {
            log.warn("[KB] 检索注入异常(fail-open), channel={}==>>{}", context.getChannelName(), e.getMessage());
            KbMetrics.error();                                               // 异常同样 fail-open（不注入）
        }
    }

    /**
     * 并行检索：每库一个 {@link Callable} 交虚拟线程执行器 {@link ExecutorService#invokeAll} 单一 bounded 等待
     * （{@link KbConstants#RETRIEVE_TIMEOUT_MS}，须 &lt; HOLD_MS）；到点或全部完成即返回，<b>超时未完成的任务被自动取消</b>
     * （cancel(true) 中断，不遗留孤儿任务）；每库返回自有列表，无共享可变状态（fail-open，红线 R6）。
     * <br/>
     * 部分结果语义：invokeAll 返回的 Future 全部 isDone——已完成者携结果、超时者 isCancelled；仅收集已完成库，其余降级放行。
     */
    private List<KbChunk> parallelRetrieve(List<AgentKnowledgeDO> hit, String query) {
        List<Callable<List<KbChunk>>> tasks = hit.stream()
                .<Callable<List<KbChunk>>>map(kb -> () -> {
                    try {


                        KbResult r = retrieverFactory.get(KbSourceEnum.of(kb.getSource()))
                                .retrieve(new KbQuery()
                                        .setQuery(query).setTopK(kb.getTopNumber())
                                        .setSimilarity(kb.getSimilarity()).setMode(SearchModeEnum.of(kb.getSearchMode()))
                                        .setConfig(kb.getSearchConfig()));
                        return r.hit(kb.getSimilarity())
                                ? KbResult.filterByScore(r.getChunks(), kb.getSimilarity())
                                : List.of();
                    } catch (Exception e) {
                        log.warn("[KB] 单库检索异常(fail-open), kbId={}, code={}==>>{}", kb.getId(), kb.getCode(), e.getMessage());
                        KbMetrics.error();
                        return List.of();
                    }
                })
                .toList();
        List<Future<List<KbChunk>>> futures;
        try {
            futures = kbExecutor.invokeAll(tasks, KbConstants.RETRIEVE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            KbMetrics.timeout();
            return List.of();
        }
        List<KbChunk> all = new ArrayList<>();
        boolean timedOut = false;
        for (Future<List<KbChunk>> f : futures) {
            if (f.isCancelled()) {                                          // 超时被取消的库 → 用已到达的部分结果
                timedOut = true;
                continue;
            }
            try {
                all.addAll(f.get());                                        // 已完成的库：get 立即返回，不阻塞
            } catch (Exception e) {                                         // 理论不达（retrieveOne 已 fail-open 兜底）
                KbMetrics.error();
            }
        }
        if (timedOut) {
            KbMetrics.timeout();
            log.warn("[KB] 并行检索整体超时({}ms), 采用已到达的部分结果, 命中库数={}",
                    KbConstants.RETRIEVE_TIMEOUT_MS, hit.size());
        }
        return all;
    }

    /** 窗口化拼接廉价消解指代（如“那这个多少钱”）：近一轮模型应答 + 本轮用户话，截断至 MAX_QUERY_CHARS；不调 LLM 改写 */
    private String buildContextualQuery(TurnContext context, String userText) {
        String botText = context.getBotText();
        String raw = Fc.isBlank(botText) ? userText : botText + " " + userText;
        // 正常情况下不会出现这么多内容，但为了防止万一，这里截断至 MAX_QUERY_CHARS
        return StrUtil.subPre(raw, KbConstants.MAX_QUERY_CHARS);
    }

    /** 跨库去重（按正文）+ 总量封顶（MAX_MERGED_CHUNKS，控 token / 防 lost-in-the-middle） */
    private List<KbChunk> dedupAndCap(List<KbChunk> chunks) {
        if (Fc.isEmpty(chunks)) {
            return List.of();
        }
        LinkedHashMap<String, KbChunk> unique = new LinkedHashMap<>();
        for (KbChunk c : chunks) {
            if (Fc.isNull(c) || Fc.isBlank(c.getContent())) {
                continue;
            }
            unique.putIfAbsent(c.getContent().trim(), c);
        }
        return unique.values().stream().limit(KbConstants.MAX_MERGED_CHUNKS).toList();
    }
}
