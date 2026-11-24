package com.qidiangk.smart.voice.realtime.relay;

import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * WS holder↔owner 每会话中继传输（方案 §5.2 L334／L335／L336），binder 无关的纯转发逻辑：
 * <ul>
 *   <li><b>holder X</b>（Python WS 落点）：{@link #bindHolder} 订阅 {@code rt:{sessionId}:dn}（收 owner 下行、转 Python），
 *       {@link #publishUp} 发 {@code rt:{sessionId}:up}（Python 上行转 owner）。</li>
 *   <li><b>owner Z</b>（AGI 落点，绑定／epoch 权威）：{@link #bindOwner} 订阅 {@code up}（收 holder 上行），
 *       {@link #publishDn} 发 {@code dn}（下行业务指令）。</li>
 *   <li><b>X==Z</b>（同进程）：发布侧检测到对端 handler 在本进程即<b>短路直投</b>，免 Redis 跳（§5.2 L334）。</li>
 * </ul>
 * 可靠性：{@code bindXxx} 内订阅<b>同步生效</b>后返回，调用方随后发布方满足“订阅先于发布”（§5.2 L335）；每方向带 seq，
 * 接收侧水位检测到缺口即触发对应 resync 回调（§5.2 L335，心跳超时 resync 属业务定时，见 §6.3，不在此层）。
 * <p>
 * 本层只携带并转发 {@code epoch}，<b>不做 epoch 裁决</b>——“owner 只认最新 epoch、拒绝重复／过期绑定”的权威在 owner
 * 业务端（§5.2 L336／§6.3 L401，阶段5 WS binder 实现）。音频不经此路（§5.2 L335），故仅低速率控制帧，接收路径可安全串行。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeRelayTransport {

    private static final String CHANNEL_PREFIX = "rt:";
    private static final String UP_SUFFIX = ":up";
    private static final String DN_SUFFIX = ":dn";

    /**
     * epoch 分段 seq 基址步长（§5.2 L336「WS 重连落任意实例」）：holder 重连可能落到<b>全新节点</b>，其
     * {@link SessionRelay} 是新建对象、上行发送序号 {@code upSendSeq} 从 0 起；而 owner 的接收水位
     * {@code upRecvSeq} 跨 holder 故障转移<b>持续存在</b>（owner 不 unbind）。若不播种，新 holder 的首帧
     * {@code ws.bound}(seq=1) 会被 owner 残留高水位当陈旧丢弃，重连永远无法裁定、看门狗耗尽即拆掉健康通话（§10.3 L577）。
     * <p>
     * 以 {@code epoch * STRIDE} 为基址播种，令<b>每个连接代次占据严格更高的 seq 区间</b>：epoch 由 owner 权威严格递增
     * （§6.3 L402 重连递增），STRIDE 取 1e9——远超单连接在 Asterisk 绝对时长上限（§5.4 7200s）内可能产生的控制帧数
     * （音频不经中继，仅低速率 JSON 帧），故同一 epoch 内 seq 绝不溢出到下一 epoch 区间，跨代次严格单调。
     */
    public static final long EPOCH_SEQ_STRIDE = 1_000_000_000L;

    private final RealtimeRelayBinder binder;

    /** sessionId → 中继状态；本节点对同一会话可同时是 holder 与 owner（X==Z）。 */
    private final Map<String, SessionRelay> relays = new ConcurrentHashMap<>();

    public RealtimeRelayTransport(RealtimeRelayBinder binder) {
        this.binder = binder;
    }

    /** 上行频道（holder→owner）。 */
    public static String upChannel(String sessionId) {
        return CHANNEL_PREFIX + sessionId + UP_SUFFIX;
    }

    /** 下行频道（owner→holder）。 */
    public static String dnChannel(String sessionId) {
        return CHANNEL_PREFIX + sessionId + DN_SUFFIX;
    }

    /**
     * 绑定 holder 角色（Python WS 落点，§5.2 L334）。<b>异节点</b>（owner 在远端，本进程 {@code upHandler==null}）时同步
     * 订阅 {@code dn} 后返回——调用方随后发布 {@code ws.bound} 才不漏收远端 owner 下行（§5.2 L335“订阅先于发布”）。
     * <p>
     * <b>X==Z</b>（owner 已在本进程绑定，{@code upHandler!=null}）时<b>跳过</b> {@code dn} 订阅：{@link #publishDn} 检测到本地
     * {@code downHandler} 必短路直投，{@code dn} 频道永不经 Redis 投递，该订阅完全冗余，省去每会话一个无谓订阅。owner 侧
     * {@code up} 订阅仍保留：它是异节点 holder 重连时经 Redis 上行的接收路径。订阅经 {@link RealtimeRelayBinder} 生产实现（Redisson
     * 原生 {@code RTopic}，异步、增删不阻塞）落地，故 X==Z 免订阅 {@code dn} 纯属冗余优化，与线程安全无关。
     *
     * @param onDown   收到 owner 下行时的回调（转发给 Python WS）
     * @param onResync 下行 seq 缺口时的 resync 回调（可空）
     */
    public void bindHolder(String sessionId, long epoch, Consumer<RealtimeRelayMessage> onDown, Runnable onResync) {
        if (Fc.isBlank(sessionId)) {
            return;
        }
        SessionRelay relay = relays.computeIfAbsent(sessionId, SessionRelay::new);
        relay.downHandler = onDown;
        relay.downResync = onResync;
        // 按 epoch 分段播种上行发送序号：新 holder 首帧 seq 必越过 owner 残留水位被接收（详见 EPOCH_SEQ_STRIDE）。
        // 取 max 防同一 epoch 重复 bindHolder 时序号回退；首次绑定 epoch=0 播种为 0，等价于原从 0 起的行为。
        relay.upSendSeq.updateAndGet(cur -> Math.max(cur, epoch * EPOCH_SEQ_STRIDE));
        // 仅异节点（owner 在远端，upHandler==null）才订阅 dn 以接收远端 owner 经 Redis 发布的下行；X==Z 时 publishDn 必短路
        // 直投本地 downHandler，dn 频道永不经 Redis 投递，订阅冗余故略过（binder 用 RTopic 异步订阅，本不阻塞，详见 javadoc）。
        if (relay.upHandler == null) {
            binder.subscribe(dnChannel(sessionId), msg -> dispatchReceived(sessionId, msg, false));
            log.info("[Relay] holder 绑定并订阅下行(异节点): session={} epoch={}", sessionId, epoch);
        } else {
            log.info("[Relay] holder 绑定(X==Z 短路直投，免订阅下行): session={} epoch={}", sessionId, epoch);
        }
    }

    /**
     * 绑定 owner 角色（AGI 落点，绑定／epoch 权威，§5.2 L334）。同步订阅 {@code up} 后返回。
     *
     * @param onUp     收到 holder 上行时的回调（owner 业务处理）
     * @param onResync 上行 seq 缺口时的 resync 回调（可空）
     */
    public void bindOwner(String sessionId, long epoch, Consumer<RealtimeRelayMessage> onUp, Runnable onResync) {
        if (Fc.isBlank(sessionId)) {
            return;
        }
        SessionRelay relay = relays.computeIfAbsent(sessionId, SessionRelay::new);
        relay.upHandler = onUp;
        relay.upResync = onResync;
        binder.subscribe(upChannel(sessionId), msg -> dispatchReceived(sessionId, msg, true));
        log.info("[Relay] owner 绑定并订阅上行: session={} epoch={}", sessionId, epoch);
    }

    /**
     * 发布上行（holder→owner，§5.2 L334）。owner 在本进程（X==Z）则短路直投，否则经 binder 发布 {@code up}。
     * 未先 {@link #bindHolder} 即发布视为调用错误，仅告警不抛。
     */
    public void publishUp(String sessionId, long epoch, String payload) {
        SessionRelay relay = relays.get(sessionId);
        if (relay == null) {
            log.warn("[Relay] 发布上行但 holder 未绑定: session={}", sessionId);
            return;
        }
        publish(relay, epoch, payload, true);
    }

    /**
     * 发布下行（owner→holder，§5.2 L334）。holder 在本进程（X==Z）则短路直投，否则经 binder 发布 {@code dn}。
     * 未先 {@link #bindOwner} 即发布视为调用错误，仅告警不抛。
     */
    public void publishDn(String sessionId, long epoch, String payload) {
        SessionRelay relay = relays.get(sessionId);
        if (relay == null) {
            log.warn("[Relay] 发布下行但 owner 未绑定: session={}", sessionId);
            return;
        }
        publish(relay, epoch, payload, false);
    }

    /** Allocate and enqueue atomically, then deliver serially without holding a lock across handlers. */
    private void publish(SessionRelay relay, long epoch, String payload, boolean up) {
        synchronized (relay) {
            long seq = (up ? relay.upSendSeq : relay.dnSendSeq).incrementAndGet();
            relay.pending.add(new PendingPublication(build(relay.sessionId, epoch, seq, payload), up));
            if (relay.publishing) {
                return;
            }
            relay.publishing = true;
        }
        RuntimeException failure = null;
        while (true) {
            PendingPublication pending;
            synchronized (relay) {
                pending = relay.pending.poll();
                if (pending == null) {
                    relay.publishing = false;
                    if (failure != null) {
                        throw failure;
                    }
                    return;
                }
            }
            try {
                Consumer<RealtimeRelayMessage> handler = pending.up ? relay.upHandler : relay.downHandler;
                if (handler != null) {
                    onReceived(relay, pending.message, pending.up);
                } else {
                    binder.publish(pending.up ? upChannel(relay.sessionId) : dnChannel(relay.sessionId), pending.message);
                }
            } catch (RuntimeException error) {
                // A failing callback must not strand concurrently queued control messages.
                if (failure == null) {
                    failure = error;
                } else if (failure != error) {
                    failure.addSuppressed(error);
                }
            }
        }
    }

    private record PendingPublication(RealtimeRelayMessage message, boolean up) { }

    /** 解绑会话中继（通话收尾／WS 关闭）：退订上下行频道并移除状态；幂等。 */
    public void unbind(String sessionId) {
        if (Fc.isBlank(sessionId)) {
            return;
        }
        SessionRelay relay = relays.remove(sessionId);
        if (relay == null) {
            return;
        }
        binder.unsubscribe(upChannel(sessionId));
        binder.unsubscribe(dnChannel(sessionId));
        log.info("[Relay] 解绑中继: session={}", sessionId);
    }

    /** 本节点当前中继会话数（诊断用）。 */
    public int relayCount() {
        return relays.size();
    }

    /** binder 订阅回调入口：会话可能已 unbind，重新查表避免向已释放状态投递。 */
    private void dispatchReceived(String sessionId, RealtimeRelayMessage msg, boolean up) {
        SessionRelay relay = relays.get(sessionId);
        if (relay != null) {
            onReceived(relay, msg, up);
        }
    }

    /**
     * 接收处理：seq 水位更新＋缺口检测（→resync），再投对应 handler。陈旧／重复（seq≤水位）丢弃。
     * 缺口时仍投递当前消息——业务 handler 须按 responseId／commandId／epoch 幂等（§6.3），resync 负责全量对齐。
     */
    private void onReceived(SessionRelay relay, RealtimeRelayMessage msg, boolean up) {
        if (msg == null) {
            return;
        }
        AtomicLong recvSeq = up ? relay.upRecvSeq : relay.dnRecvSeq;
        boolean gap;
        synchronized (relay) {
            long cur = recvSeq.get();
            if (msg.getSeq() <= cur) {
                return; // 陈旧／重复
            }
            gap = msg.getSeq() > cur + 1;
            recvSeq.set(msg.getSeq());
        }
        if (gap) {
            triggerResync(up ? relay.upResync : relay.downResync, relay.sessionId, up ? "up" : "dn", msg.getSeq());
        }
        Consumer<RealtimeRelayMessage> handler = up ? relay.upHandler : relay.downHandler;
        if (handler != null) {
            handler.accept(msg);
        }
    }

    private void triggerResync(Runnable resync, String sessionId, String dir, long seq) {
        log.warn("[Relay] {} 方向 seq 缺口（收到 seq={}），触发 resync: session={}", dir, seq, sessionId);
        if (resync != null) {
            try {
                resync.run();
            } catch (Exception e) {
                log.warn("[Relay] resync 回调异常: session={} err={}", sessionId, e.toString());
            }
        }
    }

    private static RealtimeRelayMessage build(String sessionId, long epoch, long seq, String payload) {
        return RealtimeRelayMessage.builder()
                .sessionId(sessionId).epoch(epoch).seq(seq).payload(payload).build();
    }

    /** 单会话中继状态；holder 与 owner 角色字段共存，支持 X==Z 同进程短路。 */
    private static final class SessionRelay {
        private final String sessionId;
        /** holder 角色：收 dn 的回调与 resync。 */
        private volatile Consumer<RealtimeRelayMessage> downHandler;
        private volatile Runnable downResync;
        /** owner 角色：收 up 的回调与 resync。 */
        private volatile Consumer<RealtimeRelayMessage> upHandler;
        private volatile Runnable upResync;
        /** 发送序号：holder 发 up、owner 发 dn。 */
        private final AtomicLong upSendSeq = new AtomicLong();
        private final AtomicLong dnSendSeq = new AtomicLong();
        /** 接收水位：owner 收 up、holder 收 dn。 */
        private final AtomicLong upRecvSeq = new AtomicLong();
        private final AtomicLong dnRecvSeq = new AtomicLong();
        /** Publication ordering also covers reentrant up→down callbacks without nested locks. */
        private final Queue<PendingPublication> pending = new ArrayDeque<>();
        private boolean publishing;

        SessionRelay(String sessionId) {
            this.sessionId = sessionId;
        }
    }
}
