package com.qidiangk.smart.aster.realtime;

/**
 * 会话生命周期阶段（有限状态机 FSM 的状态集合）
 * <br/>
 * 一通电话在任一时刻<b>只处于一个阶段</b>，所有迁移都通过 {@code AtomicReference#compareAndSet} 完成，
 * 天然互斥——"挂机"与"转人工"竞争同一个"离开 CONVERSING"的 CAS，谁先成功谁生效，另一个自动落空。
 *
 * <pre>
 *                 ┌────────────── hangup / 静默挂机 ──────────────┐
 *                 │                                              ▼
 *  (构造)──► CONVERSING ── transfer ──► [TRANSFER_ANNOUNCING] ──► TRANSFERRING ──► RESUMING ──► CONVERSING
 *                 │         (无播报则直接迁移)  (播报引导语)      │  (AGI 线程 Queue())      (回切成功)
 *                 │                                              │
 *                 │                                              └── 通道挂断/回切失败 ──┐
 *                 │                                                                      ▼
 *                 └──── 模型关闭/出错/挂机完成 ─────────────────────────────► TERMINATED
 *
 *  CLOSING：结束语播报中的过渡态，播完（或兜底超时）后进入 TERMINATED
 *  TRANSFER_ANNOUNCING：转人工前播报引导语的过渡态，播完（或兜底超时）后让出通道进入 TRANSFERRING
 * </pre>
 *
 * @author mr.g
 */
public enum SessionPhase {

    /** 正常对话中（含开场仲裁窗口）：可被打断、可触发技能、可挂机/转人工 */
    CONVERSING,

    /**
     * 转人工播报中：配置了转接前引导语时的过渡态，先播报让用户感知正在转接，
     * 由巡检心跳观测播完（或兜底超时）后再让出通道进入 {@link #TRANSFERRING}；未配置播报时跳过本态
     */
    TRANSFER_ANNOUNCING,

    /** 转人工进行中：已让出通道，AGI 线程正在执行阻塞的 {@code Queue()}；此阶段忽略模型的终止回调 */
    TRANSFERRING,

    /** 回切重建中：排队结束，正在重建媒体流与模型连接 */
    RESUMING,

    /** 结束语播报中：等待播完（或兜底超时）后挂机 */
    CLOSING,

    /** 终态：会话已结束，不再处理任何事件 */
    TERMINATED
}
