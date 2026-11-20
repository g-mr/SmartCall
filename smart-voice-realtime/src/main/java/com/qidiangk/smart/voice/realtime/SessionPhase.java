package com.qidiangk.smart.voice.realtime;

/**
 * 会话生命周期阶段，基于 CAS 的单值有限状态机，挂机与转人工天然互斥。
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

    /** 模型重连中：原电话和媒体流继续保持，暂停模型收发。 */
    RECONNECTING,

    /** 结束语播报中：等待播完（或兜底超时）后挂机 */
    CLOSING,

    /** 终态：会话已结束，不再处理任何事件 */
    TERMINATED
}
