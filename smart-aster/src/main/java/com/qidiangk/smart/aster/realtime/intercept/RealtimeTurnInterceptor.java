package com.qidiangk.smart.aster.realtime.intercept;

/**
 * 端对端实时对话轮次拦截器（业务逻辑插拔扩展点）
 * <br/>
 * 允许在会话生命周期的关键节点插入自定义业务逻辑（情绪分析、意图识别、数据落盘、敏感词检测等），
 * 与具体厂商模型解耦——拦截器只依赖厂商中立的 {@link TurnContext}。
 * <br/>
 * 实现为 Spring Bean 即自动注册，多个实现按 {@link #order()} 升序执行；
 * 拦截器回调运行在模型事件线程，耗时操作请自行切换线程，不得阻塞音频流。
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
