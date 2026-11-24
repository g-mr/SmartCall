package com.qidiangk.smart.voice.realtime.remoteagent;

/**
 * customize 每会话「房间桥接」协调缝（per-sessionId，由 {@link CustomizeRoomDialerRegistry} 旁路传递）。
 * <p>
 * 解耦三方对同一通话资源的访问，且严格尊重 AGI 单写者约束（方案 §6.2 L383／§8 L495）：
 * <ul>
 *   <li>{@link CustomizeRealtimeSession#connect()}（AGI 线程，启动期）建房后 {@link #bindRoom} 公布房间名——<b>不阻塞</b>；</li>
 *   <li>媒体策略 {@code CustomizeRemoteMedia.awaitSignal}（AGI 主循环）{@link #bridge()} 执行阻塞
 *       {@code Dial(PJSIP/{roomName}@{trunk},g)} 把 caller 桥进 LiveKit 房间，阻塞至通话/桥接结束。</li>
 * </ul>
 * <b>为何桥接不在 {@code connect()} 内</b>：jar {@code RealtimeCallSession.openModel} 在 {@code connect()} 返回后才
 * {@code activate()} 控制线程；若 {@code connect()} 阻塞整通 Dial，控制线程永不激活，media_ready／turn-gating 全部滞留 → 死锁。
 * 故 {@code connect()} 只走到 {@code session.prepared} 并公布房间名，真正的阻塞 Dial 落在主循环的媒体运行等待里
 * （「等待会话信号或当前电话应用返回」，与转人工同机制）。
 * <p>
 * 生产实现 {@link RemoteAgentContext} 由框架统一入口构造并按 sessionId 注册，内部委托电话桥接实现。
 * 通话收尾 finally 注销。未注册时会话 connect 明确失败，避免 caller 无法接入房间。
 *
 * @author mr.g
 */
public interface CustomizeRoomDialer {

    /** 会话建房后公布 LiveKit 房间名（{@code connect()} 内调用，非阻塞）；媒体策略据此拼接 Dial 目标。 */
    void bindRoom(String roomName);

    /**
     * 在 AGI 线程把 caller 桥进已绑定房间：执行阻塞 {@code Dial(PJSIP/{roomName}@{trunk},timeout,g)}，
     * 阻塞至通话/桥接结束（caller 挂机、LiveKit SIP 腿被拆或转人工触发）。房间名未绑定即抛异常快速失败。
     */
    void bridge() throws Exception;

    // ─────────────────────────── §7 转人工恢复：跨代次房间上下文 ───────────────────────────
    // 拨号器是 per-sessionId 唯一存活于 generation 之间的缝（会话每代次由 adapter.createSession 重建，拨号器不重建），
    // 故承接「保留房间上下文」供恢复期健康探测与复用/重派/重建，并承接转人工期只拆 SIP peer leg、终结期幂等释放。
    // 全部为 default：既有纯逻辑测试桩只关心 bindRoom/bridge；生产实现 RemoteAgentContext 覆写资源管理方法。

    /** 公布逻辑会话稳定标识（{@code connect()} 起始调用）：终结释放据此解绑 holder／注销 owner。 */
    default void bindSession(String sessionId) {
    }

    /** 建房／派发成功后登记房间上下文（供恢复期健康探测与复用；agentIdentity 可后置补齐）。 */
    default void attachRoom(String roomSid, String dispatchId, String agentIdentity) {
    }

    /** {@code session.media_ready} 后登记已绑定的 SIP peer 身份：转人工只拆这一条 leg（§7.2 L466）。 */
    default void bindParticipant(String participantIdentity, String inputTrackSid, String outputTrackSid) {
    }

    /** 当前保留的房间上下文快照（供恢复期读取）；无则返回 {@code null}。 */
    default RoomContext roomContext() {
        return null;
    }

    /** 是否存在<b>可复用</b>的保留房间：房间名在册、未释放且在保留窗口内（§7.1 L450，超窗强制走重建）。 */
    default boolean hasRoom() {
        return false;
    }

    /** 是否处于转人工暂停态（{@link #suspendForTransfer} 置位、{@link #clearTransferring} 复位）：会话 close 据此保留而非释放。 */
    default boolean isTransferring() {
        return false;
    }

    /**
     * 转人工暂停（控制线程 {@code doTransfer→pipeline.suspend}）：<b>只终止已登记的 LiveKit SIP peer leg</b>令阻塞
     * {@code Dial(...,g)} 返回，保留 caller／AGI／房间／agent（§7.2 step4）。peer 身份不明时停止操作、绝不猜测通道。
     */
    default void suspendForTransfer() {
    }

    /** 回切 AI（AGI 线程 {@code resumeAfterTransfer→pipeline.resume}）：复位转接态，允许媒体策略重新桥接。 */
    default void clearTransferring() {
    }

    /** 终结幂等释放全部 customize 通话资源（dispatch→room→holder→owner，§7.4 L487）；覆盖人工段 caller 挂机时无会话的保留房泄漏。 */
    default void release() {
    }

    // ─────────────────────────── §6.4 轮次 PCM 归档 ───────────────────────────
    // 同样落在拨号器：归档状态须跨 generation 存活（回切后新代次会话与同一媒体策略共享同一段留档），
    // 而会话每代次重建、媒体策略只被 jar 单向 drain，二者唯有经此缝交汇。

    /**
     * 本会话的 PCM 归档汇聚点；无则返回 {@code null}（测试桩不留档，调用方须空安全）。
     * 会话侧据 {@code audio.start}/{@code audio.end} 与二进制帧写入，媒体策略侧供 jar {@code record()} drain。
     */
    default CustomizePcmArchive pcmArchive() {
        return null;
    }

    // ─────────────────────────── §6.4 L417 可恢复上下文账本 ───────────────────────────
    // 仍是同一个理由：转人工回切若走重派／重建分支，Java 派发的是全新 agent 进程（chat_ctx 为空），
    // 账本必须跨 generation 存活才能在 cmd.resume 时按序回放已确认内容，否则回切后 AI 彻底失忆。

    /**
     * 本会话的可恢复上下文账本；无则返回 {@code null}（测试桩不建账，调用方须空安全）。
     * 会话侧据上行 {@code context.delta} 写入，恢复期 {@code cmd.resume} 据此回放（§6.4 L417-418）。
     */
    default CustomizeContextLedger contextLedger() {
        return null;
    }

    /**
     * 保留的房间上下文（跨代次）：恢复期据此做应用层健康确认（room SID／agent 在册）并选择复用／重派／重建（§7.1 L453-459）。
     * SID 是权威标识、name 是随机 SIP 安全标识，二者一并保存，禁止仅按名称判断归属（§6.1 L375）。
     */
    record RoomContext(String roomName, String roomSid, String dispatchId, String agentIdentity,
                       String participantIdentity) {
    }
}
