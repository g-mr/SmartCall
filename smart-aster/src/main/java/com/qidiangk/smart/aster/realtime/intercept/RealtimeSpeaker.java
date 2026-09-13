package com.qidiangk.smart.aster.realtime.intercept;

/**
 * 会话播报句柄（开放给拦截器的播报能力）
 * <br/>
 * 拦截器认领关键字拦截后，模型自动应答已被会话取消，
 * 须通过本句柄驱动后续播报（会话建立后由框架绑定到 {@link TurnContext#getSpeaker()}）。
 * <br/>
 * 播报与正常模型响应同链路：音频匀速播放、可被用户打断、参与转写与留档。
 *
 * @author mr.g
 */
public interface RealtimeSpeaker {

    /**
     * 固定文本播报：模型将原文一字不差朗读出来（固定话术场景）
     *
     * @param text 要朗读的文本
     */
    void speak(String text);

    /**
     * 指令驱动播报：模型结合指令与对话上下文自由组织语言生成应答（如把三方接口查询结果交给模型组织话术）
     *
     * @param instruction  系统指令（含业务数据与期望的应答方式）
     * @param fallbackText 模型不支持指令驱动时退化为朗读的兜底文案
     */
    void instruct(String instruction, String fallbackText);

    /**
     * 请求音频保持：异步判定期间暂停投喂模型音频，命中则丢弃缓冲播技能音频，超时/未命中则释放缓冲正常播放。
     *
     * @param timeoutMs 最长保持时间（ms），超时后自动释放缓冲恢复投喂
     */
    default void requestAudioHold(long timeoutMs) {
    }

    /**
     * 队列化固定文本播报：等待当前模型音频播完后再执行，不抢断在途音频；无音频在播则立即执行。
     *
     * @param text 要朗读的文本
     */
    default void speakQueued(String text) {
        speak(text);
    }

    /**
     * 队列化指令驱动播报：等待当前模型音频播完后再执行，不抢断在途音频；无音频在播则立即执行。
     *
     * @param instruction  系统指令
     * @param fallbackText 模型不支持指令驱动时退化为朗读的兜底文案
     */
    default void instructQueued(String instruction, String fallbackText) {
        instruct(instruction, fallbackText);
    }
}
