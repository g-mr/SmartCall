package com.qidiangk.smart.aster.realtime.function;

/**
 * 工具调用处理器（Function Calling 业务扩展点）
 * <br/>
 * 对话过程中模型请求调用工具时由会话回调，业务侧执行工具后经
 * {@code callback} 异步回传结果，会话负责把结果送回模型驱动后续应答。
 * <br/>
 * 实现为 Spring Bean 即自动生效；可注入多个实现，按 {@link #supports(FunctionCallRequest)} 路由。
 *
 * @author mr.g
 */
public interface FunctionCallHandler {

    /**
     * 是否处理该工具调用（默认全部处理，多实现时按工具名路由）
     */
    default boolean supports(FunctionCallRequest request) {
        return true;
    }

    /**
     * 执行工具调用
     * <br/>
     * 本方法运行在模型事件回调线程，耗时操作（DB/RPC）必须切换到业务线程池执行，
     * 执行完毕后务必调用 {@code callback} 回传结果（成功或失败），否则模型将一直等待。
     *
     * @param request  模型发起的调用请求
     * @param callback 结果回调（必须且仅能调用一次）
     */
    void handle(FunctionCallRequest request, java.util.function.Consumer<FunctionCallResult> callback);
}
