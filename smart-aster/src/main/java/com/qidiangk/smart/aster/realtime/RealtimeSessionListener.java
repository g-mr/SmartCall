package com.qidiangk.smart.aster.realtime;

import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;

/**
 * 端对端实时对话统一事件监听（厂商中立）
 * <br/>
 * 各厂商适配器负责把私有协议事件（WebSocket/gRPC/HTTP Streaming 等）转换为本接口回调，
 * 上层编排（{@code RealtimeCallSession}）只依赖本抽象，不感知底层协议差异。
 * <br/>
 * <b>线程约束</b>：回调运行在厂商 SDK 内部线程（通常为 WebSocket 读线程），
 * 实现方不得执行阻塞操作，耗时逻辑需切换线程执行。
 *
 * @author mr.g
 */
public interface RealtimeSessionListener {

    /** 服务端 VAD 检测到用户开始说话（模型播放中即为打断触发点） */
    default void onUserSpeechStarted() { }

    /** 服务端 VAD 检测到用户说话结束 */
    default void onUserSpeechStopped() { }

    /** 用户一句话的最终识别文本 */
    default void onUserTranscript(String transcript) { }

    /** 模型开始新一轮响应（可据此重置打断状态） */
    default void onResponseCreated() { }

    /**
     * 服务端确认会话配置生效
     *
     * @param outputSampleRate 服务端实际生效的输出音频采样率，无法解析时为 null
     */
    default void onSessionConfigured(Integer outputSampleRate) { }

    /** 模型响应音频流（PCM 原始数据） */
    default void onBotAudio(byte[] pcm) { }

    /** 模型本轮响应音频生成完毕 */
    default void onBotAudioDone() { }

    /** 模型本轮响应的完整文本 */
    default void onBotTranscript(String transcript) { }

    /** 本轮响应结束（含被用户打断而取消的情况） */
    default void onResponseDone() { }

    /**
     * 模型请求调用工具（Function Calling）
     * <br/>
     * 会话内部路由到业务侧 {@code FunctionCallHandler} 执行，
     * 结果经 {@code RealtimeModelSession#submitFunctionResult} 回传模型
     */
    default void onFunctionCall(FunctionCallRequest request) { }

    /** 对话出错 */
    default void onError(String message) { }

    /** 连接关闭 */
    default void onClosed(int code, String reason) { }
}
