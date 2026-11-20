package com.qidiangk.smart.voice.realtime.integration.asterisk;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.voice.realtime.integration.asterisk.QueueTransferListener.TransferState;
import com.qidiangk.smart.voice.realtime.transfer.TransferOutcome;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiHangupException;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;

/** 标准 Queue/Dial 操作，始终可被业务装饰器委托；只在 AGI 所有者线程执行。 */
@Slf4j
@RequiredArgsConstructor
public class AsteriskTransferOperations {
    private static final long EVENT_GRACE_MS = 500L;
    private final QueueTransferListener tracker;
    public TransferOutcome transfer(AgiSupport support, TransferRequest request) {
        if (Thread.currentThread() != support.thread()) {
            throw new IllegalStateException("标准转接必须由 AGI 所有者线程执行");
        }
        String uniqueId = support.getUniqueId();
        TransferState state = tracker.arm(uniqueId);
        try {
            // EXEC Queue/Dial 同步阻塞直至转接结束；框架会先行释放 AudioSocket 媒体流，回切时按需重建
            int appResult = request.isDirectDial()
                    ? support.exec(AsteriskCallConstants.DIAL_APP, request.dialString(),
                            String.valueOf(request.ringTime()), AsteriskCallConstants.TRANSFER_DIAL_OPTIONS)
                    : support.exec(AsteriskCallConstants.QUEUE_APP, request.queueName(), AsteriskCallConstants.QUEUE_OPTIONS,
                            AsteriskCallConstants.QUEUE_ARG_UNUSED, AsteriskCallConstants.QUEUE_ARG_UNUSED, String.valueOf(request.ringTime()));
            return readOutcome(support, state, appResult, request);
        } catch (Exception e) {
            // AgiHangupException 由 @SneakyThrows 透出（未声明受检异常），此处按 instanceof 与挂机信号双重判定
            boolean gone = e instanceof AgiHangupException || support.isHangup();
            log.warn("[Realtime] 转接执行异常, 目标={}, 通道已挂断={}, channel={}==>>{}",
                    request.target(), gone, support.getName(), e.getMessage());
            return gone ? TransferOutcome.channelGone("转接期间通道挂断")
                    : TransferOutcome.failed("转接执行异常: " + e.getMessage());
        } finally {
            tracker.disarm(uniqueId);
        }
    }

    /**
     * 转接返回后判定结果：通道存活性 → 直呼分机(DIALSTATUS) / 队列(通道变量 → AMI 事件)
     */
    private TransferOutcome readOutcome(AgiSupport support, TransferState state, int appResult, TransferRequest request)
            throws AgiHangupException {
        // 用户在转接或坐席通话中挂断：通道已失，不再回切
        if (support.isHangup()) {
            return TransferOutcome.channelGone("转接返回时通道已挂断");
        }
        // 直呼分机：以 Dial() 写入的 DIALSTATUS 为权威判定（无队列变量/事件）
        if (request.isDirectDial()) {
            return readDialOutcome(support, appResult, request);
        }
        QueueVariables vars = readVariables(support, state);
        boolean answered;
        if (vars.readable()) {
            // ABANDONED 仅在呼叫者被队列“处理过”时写入：FALSE=坐席已接听；TRUE=未接听
            // ANSWEREDTIME>0 与 AMI AgentConnect 均为“已接听”的正向证据，任一命中即认定接通
            answered = "FALSE".equalsIgnoreCase(vars.abandoned())
                    || vars.talkSeconds() > 0
                    || state.isAgentConnected();
        } else {
            // 降级：通道变量不可读（AGI 通道异常等），等待 AMI 事件补齐后仅凭坐席接听信号判定
            answered = awaitAgentConnect(state);
        }
        String detail = describe(vars, state, appResult);
        return answered
                ? TransferOutcome.answered(vars.status(), state.getAgent(), vars.waitSeconds(), vars.talkSeconds(), detail)
                : TransferOutcome.unanswered(vars.status(), vars.waitSeconds(), detail);
    }

    /**
     * 直呼分机结果判定：以 {@code Dial()} 写入的 {@code DIALSTATUS} 为权威依据。
     * ANSWER=坐席已接听（通话结束后回切承接）；BUSY/NOANSWER/CHANUNAVAIL/CONGESTION 等为未接通（回切致歉）。
     */
    private TransferOutcome readDialOutcome(AgiSupport support, int appResult, TransferRequest request)
            throws AgiHangupException {
        String dialStatus;
        try {
            dialStatus = support.getVariable(AsteriskCallConstants.VAR_DIAL_STATUS);
        } catch (Exception e) {
            if (e instanceof AgiHangupException hangup) { throw hangup; }
            log.warn("[Realtime] 直呼分机结果变量读取失败, channel={}==>>{}", support.getName(), e.getMessage());
            dialStatus = null;
        }
        boolean answered = AsteriskCallConstants.DIAL_STATUS_ANSWER.equalsIgnoreCase(dialStatus);
        String detail = "目标=" + request.dialString()
                + ", DIALSTATUS=" + (Fc.isBlank(dialStatus) ? "未写入" : dialStatus)
                + ", 应用返回码=" + appResult;
        return answered
                ? TransferOutcome.answered(dialStatus, request.dialString(), 0, 0, detail)
                : TransferOutcome.unanswered(dialStatus, 0, detail);
    }

    /**
     * 一次性读取 {@code Queue()} 结果变量：任一读取抛错即整体降级为“不可读”，避免半可信判定
     */
    private QueueVariables readVariables(AgiSupport support, TransferState state) throws AgiHangupException {
        try {
            return new QueueVariables(true,
                    support.getVariable(AsteriskCallConstants.VAR_QUEUE_STATUS),
                    support.getVariable(AsteriskCallConstants.VAR_ABANDONED),
                    Fc.toInt(support.getVariable(AsteriskCallConstants.VAR_QUEUE_WAIT), state.getWaitSeconds()),
                    Fc.toInt(support.getVariable(AsteriskCallConstants.VAR_ANSWERED_TIME), 0));
        } catch (Exception e) {
            if (e instanceof AgiHangupException hangup) { throw hangup; }
            log.warn("[Realtime] 排队结果变量读取失败, 降级为仅凭 AMI 事件判定, channel={}==>>{}",
                    support.getName(), e.getMessage());
            return new QueueVariables(false, null, null, state.getWaitSeconds(), 0);
        }
    }

    /**
     * 宽限窗口内轮询等待坐席接听事件（仅在通道变量不可读的降级路径使用）
     * <br/>
     * AMI 事件经 TCP 异步送达，可能晚于 {@code Queue()} 返回数毫秒，短窗口轮询消除该竞态
     */
    private boolean awaitAgentConnect(TransferState state) {
        long deadline = System.currentTimeMillis() + EVENT_GRACE_MS;
        while (!state.isAgentConnected() && System.currentTimeMillis() < deadline) {
            ThreadUtil.sleep(50);
        }
        return state.isAgentConnected();
    }

    /** 组装人类可读的过程描述（诊断日志用） */
    private String describe(QueueVariables vars, TransferState state, int appResult) {
        StringBuilder sb = new StringBuilder();
        sb.append("入队=").append(state.isJoined() ? "是" : "否");
        if (Fc.notNull(state.getPosition())) {
            sb.append(", 位次=").append(state.getPosition());
        }
        sb.append(", 变量可读=").append(vars.readable() ? "是" : "否");
        if (vars.readable()) {
            sb.append(", ABANDONED=").append(Fc.isBlank(vars.abandoned()) ? "未写入" : vars.abandoned());
        }
        sb.append(", 坐席接听事件=").append(state.isAgentConnected() ? "是" : "否");
        sb.append(", 应用返回码=").append(appResult);
        return sb.toString();
    }

    /**
     * {@code Queue()} 结果通道变量快照
     *
     * @param readable    变量是否读取成功（false 时其余字段不可信，须走 AMI 降级判定）
     * @param status      {@code QUEUESTATUS} 原值（未入队时不写入）
     * @param abandoned   {@code ABANDONED} 原值（TRUE=未被坐席接听，FALSE=已接听，未入队时不写入）
     * @param waitSeconds 接通坐席前的排队等待秒数
     * @param talkSeconds 与坐席的通话秒数
     */
    private record QueueVariables(boolean readable, String status, String abandoned, int waitSeconds, int talkSeconds) {
    }
}
