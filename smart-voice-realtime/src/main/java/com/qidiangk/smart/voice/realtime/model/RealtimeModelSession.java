package com.qidiangk.smart.voice.realtime.model;

/**
 * 端对端实时模型会话统一接口，屏蔽底层协议差异，生命周期与单通电话绑定。
 *
 * @author mr.g
 */
public interface RealtimeModelSession extends AutoCloseable {

    /** 建立连接并下发会话配置 */
    void connect() throws Exception;

    /** 上行用户原始 PCM 音频 */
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

    default void speakText(String text, boolean allowInterruptions) { speakText(text); }

    /** 播报技能指定的固定内容，模型适配器可针对固定话术使用专用协议。 */
    default void speakSkillText(String text) { speakText(text, true); }

    /**
     * 注入系统指令，由模型结合上下文自由生成一轮播报（静默引导、挂机结束语等）；
     * 区别于 {@link #speakText(String)} 的原文朗读。
     *
     * @param instruction 描述期望模型生成内容的系统指令
     */
    default void speakInstruction(String instruction) {
        throw new UnsupportedOperationException("当前模型不支持指令驱动播报");
    }

    default void speakInstruction(String instruction, boolean allowInterruptions) { speakInstruction(instruction); }

    /**
     * 由模型主动发起第一轮对话（未配置固定开场语时），默认退化为朗读通用开场白。
     */
    default void startConversation() {
        throw new UnsupportedOperationException("当前模型不支持主动开场，请配置 greeting 或实现该能力");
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

    /**
     * 下发本轮用户发言的授权裁决（customize 控制面门控专用；端对端厂商无此通道，默认空实现）。
     * <br/>
     * customize 的 Python 侧在 {@code turn.user_final} 后<b>阻塞等待</b> {@code turn.decision}：
     * {@code pass} 放行生成、{@code claimed} 表示 Java 已接管（Python 抛 StopResponse）、
     * {@code holding} 表示判定未完成需继续等待（同一 reqId 重登记）。owner 是裁决权威，
     * Python 绝不因本地等待超时自行放行。
     *
     * @param reqId       Python 分配的请求标识（回显用于匹配等待中的 turn）
     * @param utteranceId Python 分配的发言标识（回显）
     * @param decision    {@code pass}／{@code claimed}／{@code holding}
     */
    default void emitTurnDecision(String reqId, String utteranceId, String decision) { }

    /**
     * 下发正式响应准入确认（customize 控制面门控专用；端对端厂商默认空实现）。
     * <br/>
     * customize 的 Python 侧在 {@code response.created} 后<b>阻塞等待</b> {@code response.accepted}：
     * {@code accepted && gate==release} 才放行候选读预算发声；{@code gate==hold} 暂缓、等待
     * {@code cmd.playback_gate} 释放；{@code !accepted} 必为 {@code discard}。owner 在此分配 turnSeq、
     * 执行一次 beforeTurn 后回显。
     *
     * @param reqId      关联请求标识（系统播报可为空）
     * @param responseId 响应标识（Python 分配，或 Java 为系统播报预分配）
     * @param accepted   是否准入
     * @param turnSeq    owner 分配的轮次序号
     * @param gate       {@code hold}／{@code release}／{@code discard}
     * @param reasonCode 拒绝／门控原因（可空）
     */
    default void emitResponseAccepted(String reqId, String responseId, boolean accepted,
                                      long turnSeq, String gate, String reasonCode) { }

    /**
     * 下发播放门控释放／丢弃（customize KB 自动检索播放保持的收口；端对端厂商默认空实现）。
     * <br/>
     * 与 {@link #emitResponseAccepted} 的 {@code gate==hold} 配对：hold 到期（未命中→release）
     * 或命中裁决（→discard）后，通过本命令放行或丢弃 Python 侧暂存的候选音频。
     *
     * @param utteranceId 关联发言标识
     * @param responseId  关联响应标识（可空）
     * @param gate        {@code release}／{@code discard}
     */
    default void emitPlaybackGate(String utteranceId, String responseId, String gate) { }

    /** 连接是否已关闭 */
    boolean isClosed();

    /** 关闭会话与连接，释放资源（需幂等） */
    @Override
    void close();
}
