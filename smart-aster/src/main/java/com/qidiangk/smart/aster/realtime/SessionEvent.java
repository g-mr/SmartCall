package com.qidiangk.smart.aster.realtime;

import com.qidiangk.smart.aster.realtime.function.FunctionCallRequest;
import com.qidiangk.smart.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.smart.aster.realtime.transfer.TransferOutcome;
import com.qidiangk.smart.aster.realtime.transfer.TransferRequest;

/**
 * 会话控制事件（全部投递到会话的<b>单线程控制事件循环</b>串行处理）
 * <br/>
 * 并发模型不变量：无论事件来自 WebSocket 回调、静默巡检、技能异步还是 AGI 线程，一律只投递到控制队列，
 * 由会话独占的控制线程按 FIFO 逐件处理。因此所有会话状态（打断标志、响应生成中、轮次留档等）只在
 * 这根线程上读写，退化为普通字段（无需 volatile/Atomic）；唯一例外是高频用户上行 PCM 走独立媒体线程，
 * 且该路径只读状态、不写状态。
 *
 * @author mr.g
 */
public interface SessionEvent {

    /** 会话启动：触发拦截器 onSessionStart、启动巡检心跳 */
    record SessionStart() implements SessionEvent {}

    /** 开场仲裁到点（延迟一拍触发）：用户未先开口则播报开场语 */
    record GreetingCheck() implements SessionEvent {}

    /** 服务端 VAD 检测到用户开始说话（打断触发点） */
    record UserSpeechStarted() implements SessionEvent {}

    /** 服务端 VAD 检测到用户说话结束 */
    record UserSpeechStopped() implements SessionEvent {}

    /** 用户一句话最终识别文本 */
    record UserTranscript(String text) implements SessionEvent {}

    /** 模型开始新一轮响应 */
    record ResponseCreated() implements SessionEvent {}

    /** 服务端会话配置生效（回传输出采样率） */
    record SessionConfigured(Integer outputSampleRate) implements SessionEvent {}

    /** 模型响应音频块（PCM 原始数据，每次均为独立数组，可安全跨线程移交） */
    record BotAudio(byte[] pcm) implements SessionEvent {}

    /** 模型本轮响应音频生成完毕 */
    record BotAudioDone() implements SessionEvent {}

    /** 模型本轮响应完整文本 */
    record BotTranscript(String text) implements SessionEvent {}

    /**
     * 本轮响应结束（含被打断取消）
     *
     * @param truncated 服务端是否判定本轮<b>非正常完成</b>：response.done 的 response.status
     *                  非 completed（cancelled=VAD/主动取消打断、incomplete=触顶截断、failed=出错）时为 true。
     *                  该标志是"这轮被截断"的权威信号，早于且独立于 speech_started 的到达时序，
     *                  供上层在收尾时据实置位打断状态、修正记录与告警。
     */
    record ResponseDone(boolean truncated) implements SessionEvent {}

    /** 模型请求调用工具 */
    record FunctionCall(FunctionCallRequest request) implements SessionEvent {}

    /** 对话出错 */
    record ModelError(String message) implements SessionEvent {}

    /** 模型连接关闭 */
    record ModelClosed(int code, String reason) implements SessionEvent {}

    /** 巡检心跳（由 {@link RealtimeIdleMonitor} 周期投递，静默判定与结束语收尾均在控制线程决策） */
    record IdleTick() implements SessionEvent {}

    /** 技能请求固定文本播报 */
    record SkillSpeak(String text) implements SessionEvent {}

    /** 技能请求指令驱动播报 */
    record SkillInstruct(String instruction, String fallbackText) implements SessionEvent {}

    /** 技能请求队列化固定文本播报：等待当前模型音频播完后再执行，不抢断在途音频 */
    record SkillSpeakQueued(String text) implements SessionEvent {}

    /** 技能请求队列化指令驱动播报：等待当前模型音频播完后再执行 */
    record SkillInstructQueued(String instruction, String fallbackText) implements SessionEvent {}

    /**
     * 请求音频保持（MODEL 规则异步判定期间暂停投喂模型音频）
     *
     * @param timeoutMs 最长保持时间（ms），超时后自动释放缓冲恢复正常投喂
     */
    record AudioHoldRequested(long timeoutMs) implements SessionEvent {}

    /**
     * 技能请求挂机（结束语可为空）
     *
     * @param closingMessage 结束语（可为空）
     * @param queued         true=顺延型（AFTER_TURN）：等待模型音频播完后再执行挂机序列；false=阻断型：立即抢断
     */
    record HangupRequested(String closingMessage, boolean queued) implements SessionEvent {}

    /**
     * 请求转人工（队列排队或直呼分机，目标与“结束后是否回切 AI”均由 {@link TransferRequest} 描述）
     *
     * @param request               转接目标（队列名或直呼分机 + 超时 + 结束后是否回切 AI）
     * @param announceContent       转人工前播报内容（为空则不播报直接转接；非空则先播报、播完再转接）
     * @param announceByInstruction 播报模式：true=指令驱动模型生成引导语，false=固定话术原文朗读
     * @param queued                true=顺延型（AFTER_TURN）：等待模型音频播完后再执行转接序列；false=阻断型：立即抢断
     */
    record TransferRequested(TransferRequest request, String announceContent, boolean announceByInstruction, boolean queued) implements SessionEvent {}

    /**
     * 转人工回切：AGI 线程已完成媒体流与模型连接重建，交由控制线程复位轮次状态并进入 CONVERSING
     *
     * @param modelSession 重建后的新模型会话（在控制线程绑定，保证 modelSession 单写）
     * @param outcome      排队结果（决定回切话术走承接确认还是致歉安抚）
     */
    record Resumed(RealtimeModelSession modelSession, TransferOutcome outcome) implements SessionEvent {}
}
