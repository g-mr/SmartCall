package com.qidiangk.smart.voice.realtime.function;

import com.qidiangk.smart.voice.realtime.intercept.TurnContext;

import java.util.Map;

/**
 * 工具调用处理器，对话中模型请求调用工具时由会话回调，业务侧异步回传结果驱动后续应答。
 *
 * @author mr.g
 */
public interface FunctionCallHandler {

    /** 下发模型的工具定义（OpenAI Realtime tools 结构），name 为路由键，返回 null 表示不暴露工具。 */
    default Map<String, Object> toolDefinition() {
        return null;
    }

    /** 是否处理该工具调用（默认全部处理，多实现时按工具名路由） */
    default boolean supports(FunctionCallRequest request) {
        return true;
    }

    /**
     * 执行工具调用，耗时操作须切换到业务线程池，执行完毕后必须调用 callback 回传结果。
     *
     * @param request  模型发起的调用请求
     * @param context  厂商中立的会话上下文
     * @param callback 结果回调（必须且仅能调用一次）
     */
    void handle(FunctionCallRequest request, TurnContext context, java.util.function.Consumer<FunctionCallResult> callback);
}
