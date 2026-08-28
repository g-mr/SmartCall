package com.qidiangk.smart.aster.realtime;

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
     * 取消当前正在生成的响应
     * <br/>
     * 服务端 VAD 打断通常会自动取消响应，此方法作为本地兜底
     */
    void cancelResponse();

    /**
     * 推送文本给模型，由其作为一轮响应自然朗读出来（如开场语）
     * <br/>
     * 与普通模型响应同链路：服务端 VAD 可正常打断（Barge-in），
     * 用户音频上送与转写不受影响
     * <br/>
     * 不支持主动朗读文本的实现保持默认抛出异常即可
     *
     * @param text 要朗读的文本内容
     */
    default void speakText(String text) {
        throw new UnsupportedOperationException("当前模型不支持主动朗读文本");
    }

    /**
     * 注入系统指令并触发模型基于指令生成一轮播报（静默引导、挂机结束语等系统驱动场景）
     * <br/>
     * 与 {@link #speakText(String)} 的区别：speakText 原文朗读，本方法由模型结合上下文自由生成；
     * 响应与普通轮次同链路（可打断/转写/留档）
     * <br/>
     * 不支持的实现保持默认抛出异常即可，编排层会退化为朗读预设文案
     *
     * @param instruction 系统指令（描述期望模型生成的内容）
     */
    default void speakInstruction(String instruction) {
        throw new UnsupportedOperationException("当前模型不支持指令驱动播报");
    }

    /**
     * 由模型主动发起第一轮对话（未配置固定开场语场景）：
     * 触发模型基于系统提示词自行生成开场问候，与普通响应同链路（可被打断/转写/留档）
     * <br/>
     * 默认实现退化为朗读通用开场白兜底，支持自由开场的实现自行覆写
     */
    default void startConversation() {
        speakText("您好，请问有什么可以帮您？");
    }

    /**
     * 回传工具调用执行结果，并触发模型基于结果继续应答
     * <br/>
     * 不支持 Function Calling 的实现保持默认抛出异常即可
     *
     * @param callId    调用ID（与请求一致）
     * @param outputJson 执行结果（JSON 字符串）
     */
    default void submitFunctionResult(String callId, String outputJson) {
        throw new UnsupportedOperationException("当前模型不支持 Function Calling");
    }

    /** 连接是否已关闭 */
    boolean isClosed();

    /**
     * 关闭会话与连接，释放资源
     * <br/>
     * 通常在节点执行完毕或电话挂断时调用，需保证幂等
     */
    @Override
    void close();
}
