package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlMessages;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * customize 可恢复上下文账本（方案 §6.4 L417-418）：保存 Python 经 {@code context.delta} 上报的<b>已确认</b>
 * user／assistant 消息、工具请求与结果配对、业务注入，供媒体代次重建时经 {@code cmd.resume} 按序回放。
 * <p>
 * <b>为什么必须有它</b>：转人工回切若走「原房重派」或「新房重建」分支（§7.1 L456-457），Java 派发的是
 * <b>全新 agent 进程</b>，其 {@code chat_ctx} 为空——没有账本可回放，回切后 AI 就是彻底失忆，
 * 「我们继续刚才的话题」后面接的是一片空白，直接违反 §1 L12 的 AI→人工→AI 闭环与 §10.3 L584
 * 「已确认业务注入和工具结果按序恢复」。
 * <p>
 * <b>为什么挂在运行上下文而非模型会话上</b>：会话每代次由 {@code CustomizeRealtimeAdapter.createSession} 重建，
 * 账本挂在会话上会在重建时归零。{@link RemoteAgentContext} 按 sessionId 跨 generation 存活，
 * 同时保留账本与 {@link CustomizePcmArchive}。
 * <p>
 * <b>为什么不用于 {@code session.resync}</b>：控制 WS 重连只会回到<b>同一个</b> agent 进程（重连令牌按连接期签发，
 * 进程重启必然走新派发＋{@code session.hello}），其 {@code chat_ctx} 与已上报集合自身完好，回放反而多余；
 * 故 resync 的 {@code context} 恒为空、只回告真实 {@code contextVersion}（详见会话侧 {@code onWsBound}）。
 * <p>
 * <b>有界</b>：{@value #MAX_ITEMS} 条上限按插入序淘汰最旧——长通话下最早的条目必然已沉入模型历史，
 * 与 §6.4 L413「宁可有界也不无界持有」同一原则。线程安全：全部公开方法 {@code synchronized}，
 * 写方是 WS 中继线程、读方是 AGI 线程（{@code sendResume}）。
 *
 * @author mr.g
 * @see CustomizeRoomDialer#contextLedger()
 */
@Slf4j
public final class CustomizeContextLedger {

    /** 账本条目上限（条）：超出按插入序淘汰最旧，令长通话下账本有界。 */
    private static final int MAX_ITEMS = 128;

    /**
     * 单帧回放的字节预算：控制帧上限 1 MiB（{@code ControlCodec.MAX_CONTROL_BYTES}）的一半，
     * 余量留给信封头、条目元数据与工具 {@code arguments}。
     */
    private static final int MAX_REPLAY_BYTES = 512 * 1024;

    /** Python {@code ContextItem.role} 的 {@code Literal} 取值（回放前逐条校验，见 {@link #replayable}）。 */
    private static final Set<String> ROLES = Set.of("user", "assistant", "tool");

    /** Python {@code ContextItem.kind} 的 {@code Literal} 取值。 */
    private static final Set<String> KINDS = Set.of("message", "function_call", "function_result", "business_instruction");

    /** itemId → 条目；{@code LinkedHashMap} 保插入序（回放须<b>按序</b>，§6.4 L417），并发由方法级 {@code synchronized} 串行化。 */
    private final Map<String, ControlMessages.ContextItem> items = new LinkedHashMap<>(32, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ControlMessages.ContextItem> eldest) {
            return size() > MAX_ITEMS;
        }
    };

    /** 已确认上下文版本：每接纳一批增量即推进到其 {@code contextVersion}，<b>只增不减</b>（滞后重报不回退）。 */
    private long version = 0L;

    /**
     * 接纳一批已确认条目（幂等：同 {@code itemId} 只保留最后一次）。
     *
     * @param baseVersion    上报方所持基准版本
     * @param contextVersion 本批推进到的版本，契约要求 {@code == baseVersion + 1}
     * @param incoming       条目；{@code null} 视为空批
     * @return 是否接纳。仅在<b>版本步进违例</b>时为 {@code false}（整帧拒收、账本不变），
     *         调用方据此决定不回 ACK——不确定结果不得报作成功（§10.5 L609）
     */
    public synchronized boolean append(long baseVersion, long contextVersion, List<ControlMessages.ContextItem> incoming) {
        if (contextVersion != baseVersion + 1L) {
            // 契约违例（Python ContextDelta.version_step 同此约束）：整帧拒收，绝不静默改写版本号
            log.warn("[CtxLedger] 上下文版本步进非法，整帧拒收: base={} version={}", baseVersion, contextVersion);
            return false;
        }
        if (contextVersion <= version) {
            // 滞后／重报：按 itemId 幂等合并，版本不回退（重报不得让回放出现重复条目）
            merge(incoming);
            return true;
        }
        if (baseVersion != version) {
            // 缺口：中间有增量未达（通道拥塞／断连丢弃）。如实告警后仍按实收合并——
            // 少几条已确认内容远好于账本永久卡在此版本、此后所有上报全被拒（那等于恢复能力彻底失效）。
            log.warn("[CtxLedger] 上下文版本存在缺口，按实收合并: 本地={} base={} version={}",
                    version, baseVersion, contextVersion);
        }
        merge(incoming);
        version = contextVersion;
        return true;
    }

    /** 当前已确认上下文版本（{@code cmd.resume}／{@code session.resync} 回放用）。 */
    public synchronized long version() {
        return version;
    }

    /**
     * 按插入序的回放快照（{@code cmd.resume} 用），且<b>总字节有界</b>；无内容时为空表而非 {@code null}。
     * <p>
     * 从最新往旧累加估算字节，超预算即止（丢弃最旧），返回仍按插入序。目的是不让「{@value #MAX_ITEMS} 条长文本」
     * 把 {@code cmd.resume} 撑过 1 MiB 帧限：那会让 {@code ControlCodec.encode} 抛异常、恢复命令根本发不出去，
     * 回切失败整通被拆——少恢复几条旧上下文远好于回不了 AI。丢弃条数如实告警（§10.5 L609）。
     */
    public synchronized List<ControlMessages.ContextItem> snapshot() {
        List<ControlMessages.ContextItem> all = List.copyOf(items.values());
        int budget = MAX_REPLAY_BYTES;
        int from = all.size();
        for (int i = all.size() - 1; i >= 0; i--) {
            budget -= estimate(all.get(i));
            if (budget < 0) {
                break;
            }
            from = i;
        }
        if (from > 0) {
            log.warn("[CtxLedger] 回放快照超字节预算，丢弃最旧 {} 条: 总={} 保留={}",
                    from, all.size(), all.size() - from);
        }
        return all.subList(from, all.size());
    }

    /** 条目字节估算：CJK 在 UTF-8 下最多 3 字节/字符故按 3 倍计，元数据与 {@code arguments} 取固定余量。 */
    private static int estimate(ControlMessages.ContextItem item) {
        int text = (item.getText() == null) ? 0 : item.getText().length() * 3;
        int generated = (item.getGeneratedText() == null) ? 0 : item.getGeneratedText().length() * 3;
        int args = (item.getArguments() == null) ? 0 : 512;
        return text + generated + args + 192;
    }

    private void merge(List<ControlMessages.ContextItem> incoming) {
        if (incoming == null) {
            return;
        }
        for (ControlMessages.ContextItem item : incoming) {
            if (replayable(item)) {
                items.put(item.getItemId(), item);
            }
        }
    }

    /**
     * 回放前的<b>信任边界</b>校验：Python {@code ContextItem} 用 {@code Literal} 约束 role／kind 且带 correlation
     * 校验器，任一不合规都会令 Python <b>整帧丢弃 {@code cmd.resume}</b>（{@code extra=forbid} 的 fail-closed 语义）。
     * 恢复命令一丢，新 agent 永远停在暂停态、caller 接不回 AI——比少恢复几条上下文严重得多，故 Java 必须
     * <b>只回放自己确知对端能解析的条目</b>（与 {@code normalizeGate}／{@code normalizeStatus} 同一理由）。
     * <p>
     * 不合规条目<b>单条</b>剔除并告警，其余照收：整批拒收会把好条目一起丢掉，反而少恢复内容。
     */
    private static boolean replayable(ControlMessages.ContextItem item) {
        if (item == null || Fc.isBlank(item.getItemId()) || item.getText() == null
                || !ROLES.contains(item.getRole()) || !KINDS.contains(item.getKind())) {
            log.warn("[CtxLedger] 剔除不合规上下文条目(itemId/role/kind/text 非法): itemId={}",
                    (item == null) ? null : item.getItemId());
            return false;
        }
        String kind = item.getKind();
        // 以下三条逐字镜像 Python ContextItem.correlation：缺任一都会让对端整帧拒收
        if (("function_call".equals(kind) || "function_result".equals(kind)) && Fc.isBlank(item.getCallId())) {
            log.warn("[CtxLedger] 剔除缺 callId 的工具条目: itemId={} kind={}", item.getItemId(), kind);
            return false;
        }
        if ("function_call".equals(kind) && (Fc.isBlank(item.getName()) || item.getArguments() == null)) {
            log.warn("[CtxLedger] 剔除缺 name/arguments 的工具请求: itemId={}", item.getItemId());
            return false;
        }
        if ("business_instruction".equals(kind) && Fc.isBlank(item.getCommandId())) {
            log.warn("[CtxLedger] 剔除缺 commandId 的业务注入: itemId={}", item.getItemId());
            return false;
        }
        return true;
    }
}
