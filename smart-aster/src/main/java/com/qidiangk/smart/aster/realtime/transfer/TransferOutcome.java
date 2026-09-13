package com.qidiangk.smart.aster.realtime.transfer;

import jodd.util.StringPool;
import top.jpower.core.util.utils.Fc;

/**
 * 转人工结果（{@code Queue()} 返回后一次性判定的快照）
 * <br/>
 * 判定信号来自两处，互为补充：
 * <ul>
 *   <li>AMI 事件：{@code QueueCallerJoin}/{@code AgentConnect}（见 {@code QueueTransferListener}），
 *       通道变量读取失败时的降级依据</li>
 *   <li>通道变量：{@code QUEUESTATUS}/{@code ANSWEREDTIME}/{@code QUEUEWAIT}，
 *       由 {@code Queue()} 应用在返回前写入，是最权威的结果描述</li>
 * </ul>
 *
 * @param status      结果分类，决定后续是回切 AI 客服还是收尾挂机
 * @param queueStatus {@code QUEUESTATUS} 原值（TIMEOUT/FULL/CONTINUE/...），读取失败为空串
 * @param agent       接听坐席标识（interface 或 memberName），未接听为空串
 * @param waitSeconds 接通坐席前的排队等待秒数
 * @param talkSeconds 与坐席的通话秒数
 * @param detail      人类可读的过程描述（日志与观测用）
 * @author mr.g
 */
public record TransferOutcome(Status status, String queueStatus, String agent,
                              int waitSeconds, int talkSeconds, String detail) {

    /** 转人工结果分类 */
    public enum Status {
        /** 坐席已接听，通话结束后 {@code Queue()} 返回调用方（选项 c 生效） */
        ANSWERED,
        /** 坐席未接听：无空闲坐席/振铃超时/排队超时/呼叫者放弃 */
        UNANSWERED,
        /** 通道已不存在（用户挂机等），不可回切 */
        CHANNEL_GONE,
        /** 排队执行异常且无法判定结果，不可回切 */
        FAILED
    }

    /** 是否可回切 AI 客服继续服务（仅通道仍存活且结果可判定） */
    public boolean resumable() {
        return status == Status.ANSWERED || status == Status.UNANSWERED;
    }

    /** 坐席是否曾接听（决定回切话术走承接还是致歉） */
    public boolean answered() {
        return status == Status.ANSWERED;
    }

    /** 坐席已接听且通话结束 */
    public static TransferOutcome answered(String queueStatus, String agent, int waitSeconds, int talkSeconds, String detail) {
        return new TransferOutcome(Status.ANSWERED, Fc.toStr(queueStatus), Fc.toStr(agent), waitSeconds, talkSeconds, Fc.toStr(detail));
    }

    /** 坐席未接听（通道仍存活，可回切 AI 客服） */
    public static TransferOutcome unanswered(String queueStatus, int waitSeconds, String detail) {
        return new TransferOutcome(Status.UNANSWERED, Fc.toStr(queueStatus), StringPool.EMPTY, waitSeconds, 0, Fc.toStr(detail));
    }

    /** 通道已挂断（不可回切） */
    public static TransferOutcome channelGone(String detail) {
        return new TransferOutcome(Status.CHANNEL_GONE, StringPool.EMPTY, StringPool.EMPTY, 0, 0, Fc.toStr(detail));
    }

    /** 排队执行异常（不可回切，按失败收尾） */
    public static TransferOutcome failed(String detail) {
        return new TransferOutcome(Status.FAILED, StringPool.EMPTY, StringPool.EMPTY, 0, 0, Fc.toStr(detail));
    }
}
