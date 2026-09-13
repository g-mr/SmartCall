package com.qidiangk.smart.aster.realtime.model;

/**
 * 端对端实时模型会话统一接口（厂商 + 协议中立）
 * <br/>
 * 屏蔽底层对接协议差异（WebSocket、gRPC、HTTP Streaming 等），
 * 上层编排只面向本接口编程：
 * <ul>
 *   <li>上行：{@link #appendAudio(byte[])} 持续投喂用户 PCM 音频</li>
 *   <li>下行：事件统一经 {@link RealtimeSessionListener} 回调</li>
 *   <li>打断：{@link #cancelResponse()} 取消当前生成</li>
 *   <li>工具调用：{@link #submitFunctionResult(String, String)} 回传执行结果</li>
 * </ul>
 * <br/>
 * 实例由 {@link RealtimeModelAdapter#createSession} 创建，生命周期与单通电话绑定，不可复用。
 *
 * @author mr.g
 */
public interface RealtimeModelSession extends AutoCloseable {

    /**
     * 建立连接并下发会话配置（音色、提示词、采样率、VAD、工具定义等）
     *
     * @throws Exception 连接或配置失败
     */
    void connect() throws Exception;

    /**
     * 上行用户音频
     *
     * @param pcm 原始 PCM 音频块（采样率与 {@link RealtimeModelAdapter#getInputSampleRate(RealtimeSessionConfig)} 一致，无文件头），
     *            编码（如 Base64）由实现内部处理
     */
    void appendAudio(byte[] pcm);

    /**
     * 取消当前正在生成的响应（服务端 VAD 打断通常已自动取消，此为本地兜底）。
     * <br/>
     * 实现需自行消化“应答已发起但 response.created 未抵达”的在途竞态，属协议层细节，不上泄给编排层。
     */
    void cancelResponse();

    /**
     * 推送文本给模型原文朗读（如开场语），与普通响应同链路（可被打断/转写）。
     *
     * @param text 要朗读的文本内容
     */
    default void speakText(String text) {
        throw new UnsupportedOperationException("当前模型不支持主动朗读文本");
    }

    /**
     * 注入系统指令，由模型结合上下文自由生成一轮播报（静默引导、挂机结束语等）；
     * 区别于 {@link #speakText(String)} 的原文朗读。
     *
     * @param instruction 描述期望模型生成内容的系统指令
     */
    default void speakInstruction(String instruction) {
        throw new UnsupportedOperationException("当前模型不支持指令驱动播报");
    }

    /**
     * 由模型主动发起第一轮对话（未配置固定开场语时），默认退化为朗读通用开场白。
     */
    default void startConversation() {
        speakText("您好，请问有什么可以帮您？");
    }

    /**
     * 回传工具调用结果并触发模型继续应答，等价于 {@code submitFunctionResult(callId, outputJson, true)}。
     *
     * @param callId     调用ID（与请求一致）
     * @param outputJson 执行结果（JSON 字符串）
     */
    default void submitFunctionResult(String callId, String outputJson) {
        submitFunctionResult(callId, outputJson, true);
    }

    /**
     * 回传工具调用结果，按需触发模型继续应答。
     *
     * @param callId          调用ID（与请求一致）
     * @param outputJson      执行结果（JSON 字符串）
     * @param triggerResponse 为 false 时仅提交 function_call_output 收尾，不发起新响应（系统已自行播报场景）
     */
    default void submitFunctionResult(String callId, String outputJson, boolean triggerResponse) {
        throw new UnsupportedOperationException("当前模型不支持 Function Calling");
    }

    /** 连接是否已关闭 */
    boolean isClosed();

    /** 关闭会话与连接，释放资源（需幂等） */
    @Override
    void close();
}
