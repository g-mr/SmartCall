package com.qidiangk.smart.voice.realtime.intercept;

/**
 * 端对端实时对话轮次拦截器，在会话关键节点插入自定义业务逻辑，与厂商模型解耦。
 *
 * @author mr.g
 */
public interface RealtimeTurnInterceptor {

    /** 执行顺序（越小越先执行） */
    default int order() {
        return 0;
    }

    /**
     * 会话建立后、进入对话循环前触发
     */
    default void onSessionStart(TurnContext context) {
    }

    /** 恢复成功后通知宿主更新关联状态，不重复触发开始钩子。 */
    default void onSessionResumed(TurnContext context) {
    }

    /**
     * 用户转写前置校验（确定性关键字拦截点）
     * <br/>
     * 用户一句话转写完成后触发，此时模型的服务端 VAD 自动应答可能已开始生成。
     * 返回 true 表示认领拦截本句话：会话取消当前（或即将到达的）模型自动应答、
     * 该被取消轮次不再触发 {@link #beforeTurn}（{@link #afterTurn} 仍触发且可观察到打断状态），
     * 实现方须自行通过 {@link TurnContext#getSpeaker()} 驱动后续播报（固定话术或指令驱动）；
     * 返回 false 表示放行，继续走正常模型推断（含 Function Calling）。
     * <br/>
     * 多个实现按 {@link #order()} 升序执行，首个返回 true 者生效。
     * 本方法运行在模型事件线程，只做轻量关键字判定，查询等异步操作须切换线程执行。
     */
    default boolean interceptUserText(TurnContext context) {
        return false;
    }

    /** 需要异步纯判定的扩展显式启用，未启用时沿用 boolean 快速路径。 */
    default boolean usesAsyncDecision() { return false; }

    /** 扩展必须通过租约提交结果；不能在计算线程直接启动业务动作。 */
    default void decideUserText(TurnContext context, TurnDecisionLease lease) { lease.pass(); }

    /**
     * 每轮模型响应开始前触发（此时 {@link TurnContext#getUserText()} 为用户最新一句话）
     */
    default void beforeTurn(TurnContext context) {
    }

    /**
     * 每轮模型响应结束后触发（含被用户打断而提前结束的情况，
     * 此时模型文本/音频留档为被打断前已生成的部分）
     */
    default void afterTurn(TurnContext context) {
    }

    /**
     * 会话结束（挂断/连接关闭/出错）后触发，适合做汇总落盘
     */
    default void onSessionEnd(TurnContext context) {
    }
}
