package com.qidiangk.smart.aster.realtime.intercept;

/**
 * 会话通话控制句柄（开放给拦截器/技能动作的通话级控制能力）
 * <br/>
 * 与 {@link RealtimeSpeaker} 播报句柄互补：播报驱动"说"，本句柄驱动"挂断/转接"。
 * 会话绑定模型连接后由框架注入 {@link TurnContext#getCallControl()}。
 *
 * @author mr.g
 */
public interface RealtimeCallControl {

    /**
     * 挂断通话：结束语非空时先播报，待播放完成后再挂断；为空则直接挂断
     *
     * @param closingMessage 结束语（可为空）
     */
    void hangup(String closingMessage);

    /**
     * 队列化挂断（AFTER_TURN 顺延型）：等待当前模型音频播放完毕后再执行挂机序列，不抢断在途音频。
     * 若当前无音频在播则立即执行，行为等同 {@link #hangup(String)}。
     *
     * @param closingMessage 结束语（可为空）
     */
    default void hangupQueued(String closingMessage) {
        hangup(closingMessage);
    }

    /**
     * 转人工队列：让出通道交由 {@code Queue()} 排队（无需任何转接拨号计划），
     * 排队结束后自动把通道接回 AI 客服继续服务：
     * <ul>
     *   <li>坐席未接听/排队超时 → 回切并播报致歉承接</li>
     *   <li>坐席接听后挂断 → 回切并播报承接确认</li>
     *   <li>用户挂机或回切失败 → 结束通话</li>
     * </ul>
     * 本方法仅投递请求即刻返回，实际排队在 AGI 主线程执行；重复调用仅首次生效（回切后可再次触发）。
     * <br/>
     * 若 {@code announceContent} 非空，先播报转接引导语让用户感知正在转接，待播完（或兜底超时）后再让出通道入队。
     *
     * @param queueName             目标坐席队列名（queues.conf 中的队列名）
     * @param ringTime              排队超时（秒），到点即退出排队回切 AI 客服；非正数按默认值兜底
     * @param announceContent       转人工前播报内容（为空则不播报直接入队）
     * @param announceByInstruction 播报模式：true=指令驱动模型结合上下文生成引导语，false=固定话术原文朗读
     */
    void transfer(String queueName, int ringTime, String announceContent, boolean announceByInstruction);

    /**
     * 队列化转人工（AFTER_TURN 顺延型）：等待当前模型音频播放完毕后再执行转接序列，不抢断在途音频。
     * 若当前无音频在播则立即执行，行为等同 {@link #transfer}。
     */
    default void transferQueued(String queueName, int ringTime, String announceContent, boolean announceByInstruction) {
        transfer(queueName, ringTime, announceContent, announceByInstruction);
    }
}
