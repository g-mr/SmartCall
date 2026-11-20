package com.qidiangk.smart.voice.realtime.remoteagent;

import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitClient;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** 每通电话唯一的远端资源上下文，跨模型连接 generation 存活。桥接能力独立注入。 */
@Slf4j
public class RemoteAgentContext implements CustomizeRoomDialer {

    /**
     * 转人工保留窗口（§7.1 L450，默认 300s）：超窗后 {@link #hasRoom()} 返 false，恢复强制走「新房重建」分支，
     * 旧房间由 LiveKit {@code empty_timeout}/{@code departure_timeout}（配置 360s，留清理余量）兜底回收。
     */
    private static final long RETENTION_WINDOW_MS = 300_000L;

    private final RoomBridge bridge;
    /** §7 转人工只拆 SIP peer leg／终结释放房间与派发（ Twirp 服务端 API，无 Java SDK）。 */
    private final LiveKitClient livekit;
    /** §7 终结释放时解绑 holder 连接、注销 owner（中继生命周期唯一收口）。 */
    private final CustomizeWsBinder binder;
    /** §6.4 轮次 PCM 归档汇聚点：per-session，跨 generation 存活，随本拨号器一并释放。 */
    private final CustomizePcmArchive pcmArchive = new CustomizePcmArchive();
    /** §6.4 L417 可恢复上下文账本：per-session，跨 generation 存活（重派／重建分支的新 agent 靠它恢复记忆）。 */
    private final CustomizeContextLedger contextLedger = new CustomizeContextLedger();

    // ── 跨代次房间上下文（AGI 线程 connect 写、WS 中继线程 prepared/media_ready 写、AGI 线程恢复读；volatile 仅保证可见性） ──
    private volatile String sessionId;
    /** 会话建房后公布的 LiveKit 房间名（Dial 目标／RemoveParticipant／DeleteRoom 依据）。 */
    private volatile String roomName;
    private volatile String roomSid;
    private volatile String dispatchId;
    private volatile String agentIdentity;
    /** 已绑定的 SIP peer 身份：转人工只拆这一条 leg（§7.2 L466，身份不明绝不猜测）。 */
    private volatile String participantIdentity;

    // ── 转接／释放态（控制线程 suspend、AGI 线程 resume/release 跨线程，CAS 保证幂等与互斥） ──
    private final AtomicBoolean transferring = new AtomicBoolean(false);
    private final AtomicBoolean released = new AtomicBoolean(false);
    /** 最近一次转人工暂停时刻（ms）：保留窗口判定基准（§7.1 L450）。 */
    private volatile long suspendedAt;

    public RemoteAgentContext(RoomBridge bridge, LiveKitClient livekit, CustomizeWsBinder binder) {
        this.bridge = Objects.requireNonNull(bridge, "缺少电话桥接能力");
        this.livekit = Objects.requireNonNull(livekit, "缺少 LiveKitClient");
        this.binder = Objects.requireNonNull(binder, "缺少控制连接绑定器");
    }

    @Override
    public void bindSession(String sessionId) {
        this.sessionId = sessionId;
    }

    @Override
    public void bindRoom(String roomName) {
        if (Fc.isBlank(roomName)) {
            throw new IllegalArgumentException("bindRoom 房间名不能为空");
        }
        this.roomName = roomName;
        log.debug("[RemoteAgentContext] 已绑定房间: {}", roomName);
    }

    @Override
    public void attachRoom(String roomSid, String dispatchId, String agentIdentity) {
        // 增量登记：建房后先记 roomSid/dispatchId，prepared 到达再补 agentIdentity（null 不覆盖既有值）
        if (Fc.isNotBlank(roomSid)) {
            this.roomSid = roomSid;
        }
        if (Fc.isNotBlank(dispatchId)) {
            this.dispatchId = dispatchId;
        }
        if (Fc.isNotBlank(agentIdentity)) {
            this.agentIdentity = agentIdentity;
        }
    }

    @Override
    public void bindParticipant(String participantIdentity, String inputTrackSid, String outputTrackSid) {
        // 只在新值非空时覆盖：本代 SIP peer 身份由 session.media_ready 唯一权威登记，
        // 空值不得把已登记身份抹掉（否则转人工时误入「身份不明」分支、拆不掉阻塞 Dial）。
        if (Fc.isNotBlank(participantIdentity)) {
            this.participantIdentity = participantIdentity;
        }
    }

    @Override
    public RoomContext roomContext() {
        return new RoomContext(roomName, roomSid, dispatchId, agentIdentity, participantIdentity);
    }

    @Override
    public CustomizePcmArchive pcmArchive() {
        return pcmArchive;
    }

    @Override
    public CustomizeContextLedger contextLedger() {
        return contextLedger;
    }

    @Override
    public boolean hasRoom() {
        if (released.get() || Fc.isBlank(roomName)) {
            return false;
        }
        long sat = suspendedAt;
        // 未经历转人工（sat==0，防御性）或在保留窗口内即可复用；超窗强制恢复走重建分支（§7.1 L450）
        return sat == 0L || (System.currentTimeMillis() - sat) <= RETENTION_WINDOW_MS;
    }

    @Override
    public boolean isTransferring() {
        return transferring.get();
    }

    @Override
    public void bridge() throws Exception {
        if (Fc.isBlank(roomName)) { throw new IllegalStateException("桥接前未绑定房间名"); }
        bridge.bridge(roomName);
    }

    @Override
    public void suspendForTransfer() {
        // 先置转接态并记暂停时刻：会话 close() 据此保留房间、hasRoom() 据此判定保留窗口
        transferring.set(true);
        suspendedAt = System.currentTimeMillis();
        String room = this.roomName;
        String peer = this.participantIdentity;
        if (Fc.isBlank(room) || Fc.isBlank(peer)) {
            // §7.2 L466：peer 身份不明时停止操作，禁止猜测通道。仅标记转接态；阻塞 Dial 由 caller 挂机/收尾自然收敛。
            log.warn("[CustomizeDialer] 转人工但 SIP peer 身份不明，跳过 RemoveParticipant(不猜测通道): room={} peer={}", room, peer);
            return;
        }
        try {
            // 只终止已登记的 SIP peer leg（保留 caller/AGI/房间/agent）：LiveKit 拆腿→livekit-sip BYE→Asterisk，
            // 阻塞 Dial(...,g) 随之返回，AGI 主循环取出 TRANSFER 信号执行人工 Queue/Dial（§7.2 step4-5）。
            livekit.removeParticipant(room, peer);
            // 该 leg 已终止、身份即刻失效，必须清空：回切后新腿的身份由新代次的 session.media_ready
            // 重新登记（§7.1 L455「重新 Dial，绑定新 SIP participant」）。若残留，一旦新身份没等到，
            // 下一次转人工就会对已删除的 participant 假装操作，而非走 §7.2 L466 的「身份不明即停止、
            // 禁止猜测通道」诚实分支。
            this.participantIdentity = null;
            log.info("[CustomizeDialer] 转人工：已移除 SIP peer leg(保留房间/agent): room={} peer={}", room, peer);
        } catch (RuntimeException e) {
            // RemoveParticipant 失败不阻断转接：Dial 仍会因 caller 侧收敛返回，房间由终结 release/保留窗口兜底。
            // 此时 leg 可能仍在册，故**保留**身份供 §7.4 L490 的重试按已确认 participant 再次拆腿。
            log.warn("[CustomizeDialer] RemoveParticipant 异常(转接继续): room={} peer={} err={}", room, peer, e.toString());
        }
    }

    @Override
    public void clearTransferring() {
        transferring.set(false);
    }

    @Override
    public void release() {
        releaseRemoteResources();
        pcmArchive.clear();
    }

    /** 模型连接关闭时释放远端资源；媒体收尾前仍可提取最后一轮归档。 */
    public void releaseRemoteResources() {
        // 幂等：仅首个调用者执行清理（media.close 与 session.close 可能都触发，或人工段挂机单触发）
        if (!released.compareAndSet(false, true)) {
            return;
        }
        String room = this.roomName;
        String disp = this.dispatchId;
        String sid = this.sessionId;
        // 逆序、逐项 best-effort（不互相阻断）：dispatch → room → holder → owner（§7.4 L487）
        if (Fc.isNotBlank(disp) && Fc.isNotBlank(room)) {
            try {
                livekit.deleteDispatch(room, disp);
            } catch (RuntimeException e) {
                log.warn("[CustomizeDialer] deleteDispatch 异常(忽略): session={} dispatch={} err={}", sid, disp, e.toString());
            }
        }
        if (Fc.isNotBlank(room)) {
            try {
                livekit.deleteRoom(room);
            } catch (RuntimeException e) {
                log.warn("[CustomizeDialer] deleteRoom 异常(忽略): session={} room={} err={}", sid, room, e.toString());
            }
        }
        if (Fc.isNotBlank(sid)) {
            try {
                binder.closeHolder(sid, "session_released");
            } catch (RuntimeException e) {
                log.warn("[CustomizeDialer] closeHolder 异常(忽略): session={} err={}", sid, e.toString());
            }
            try {
                binder.unregisterOwner(sid);
            } catch (RuntimeException e) {
                log.warn("[CustomizeDialer] unregisterOwner 异常(忽略): session={} err={}", sid, e.toString());
            }
        }
        // 清态（保留 released=true 幂等标记，杜绝恢复期误判 hasRoom）
        transferring.set(false);
        // 释放留档缓冲（在途段与 PCM 前缀），杜绝已终结会话滞留大对象（§7.4 L487）
        this.roomName = null;
        this.roomSid = null;
        this.dispatchId = null;
        this.agentIdentity = null;
        this.participantIdentity = null;
        log.info("[CustomizeDialer] 已释放 customize 通话资源: session={} room={} dispatch={}", sid, room, disp);
    }
}
