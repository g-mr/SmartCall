package com.qidiangk.smart.voice.realtime.intercept;

/**
 * 会话播报句柄，拦截器认领关键字拦截后通过本句柄驱动后续播报。
 *
 * @author mr.g
 */
public interface RealtimeSpeaker {

    /** 固定文本播报，模型将原文一字不差朗读出来 */
    void speak(String text);

    /** 指令驱动播报，模型结合指令与对话上下文自由组织语言生成应答 */
    void instruct(String instruction, String fallbackText);

    /** 请求音频保持，异步判定期间暂停投喂模型音频，超时后自动释放 */
    default void requestAudioHold(long timeoutMs) {
    }

    /** 队列化固定文本播报，等待当前模型音频播完后再执行 */
    default void speakQueued(String text) {
        speak(text);
    }

    /** 队列化指令驱动播报，等待当前模型音频播完后再执行 */
    default void instructQueued(String instruction, String fallbackText) {
        instruct(instruction, fallbackText);
    }
}
