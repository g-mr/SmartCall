package com.qidiangk.smart.voice.realtime.remoteagent;

/** Per-call control-room and media coordination across agent generations. */
public interface CustomizeRoomDialer {

    void bindRoom(String roomName);

    int bridge() throws Exception;

    default void attachMedia(String uuid, String host, int port) {
    }

    // ─────────────────────────── §7 转人工恢复：跨代次房间上下文 ───────────────────────────
    // 拨号器是 per-sessionId 唯一存活于 generation 之间的缝（会话每代次由 adapter.createSession 重建，拨号器不重建），
    // 保留房间上下文供恢复期健康探测与复用、重派或重建，并支持媒体暂停和终结释放。
    // 全部为 default：既有纯逻辑测试桩只关心 bindRoom/bridge；生产实现 RemoteAgentContext 覆写资源管理方法。

    /** 公布逻辑会话稳定标识（{@code connect()} 起始调用）：终结释放据此解绑 holder／注销 owner。 */
    default void bindSession(String sessionId) {
    }

    /** 建房／派发成功后登记房间上下文（供恢复期健康探测与复用；agentIdentity 可后置补齐）。 */
    default void attachRoom(String roomSid, String dispatchId, String agentIdentity) {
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

    /** Marks the call as transferring while the agent closes the current connection. */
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
     * 保存权威 SID 和随机房间名，恢复时以 SID 确认房间归属。
     */
    record RoomContext(String roomName, String roomSid, String dispatchId, String agentIdentity,
                       String audioSocketUuid) {
    }
}
