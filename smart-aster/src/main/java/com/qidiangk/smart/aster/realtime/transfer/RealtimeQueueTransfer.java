package com.qidiangk.smart.aster.realtime.transfer;

import cn.hutool.core.thread.ThreadUtil;
import com.qidiangk.smart.aster.constants.CallMessageTypeEnum;
import com.qidiangk.smart.aster.constants.VariableNameEnum;
import com.qidiangk.smart.aster.realtime.RealtimeCallSession;
import com.qidiangk.smart.aster.realtime.skill.utils.SkillConstants;
import com.qidiangk.smart.aster.realtime.transfer.QueueTransferListener.TransferState;
import com.qidiangk.smart.aster.service.IProcessService;
import com.qidiangk.smart.aster.utils.RecordUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiHangupException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.asterisk.properties.AsteriskMediaProperties;
import top.jpower.core.deploy.property.JpowerProperties;
import top.jpower.core.util.utils.Fc;

/**
 * 端对端实时对话转人工执行器（{@code Queue()} 排队 + AMI 事件校验 + 智能回切）
 * <br/>
 * 呼叫者入队只能由 {@code Queue()} 拨号计划应用完成（Asterisk 无对应的入队 AMI 动作），因此本执行器
 * 直接在<b>持有通道的 AGI 线程</b>上执行 {@code Queue()}：无需为转接编写拨号计划上下文，通道始终留在
 * AGI 脚本手中，排队返回后即可原路回切 AI 客服。
 * <br/>
 * 回切闭环（对应 {@code Queue()} 的 {@code c}/{@code n} 选项，见 {@link SkillConstants#QUEUE_OPTIONS}）：
 * <ul>
 *   <li><b>坐席未接听</b>（无空闲坐席/振铃超时/排队超时/呼叫者放弃）→ {@code Queue()} 返回，
 *       通道仍存活 → 回切 AI 客服并播报致歉承接</li>
 *   <li><b>坐席接听后挂断</b> → 选项 {@code c} 使通话回到调用方而非整通挂断 →
 *       回切 AI 客服并播报承接确认</li>
 *   <li><b>通道已挂断</b>（用户在排队或坐席通话中挂机）→ 不可回切，交由主循环收尾</li>
 *   <li><b>排队执行异常</b> → 通道存活则按“未接通”回切（降级保服务），通道已失则收尾</li>
 * </ul>
 * 结果判定以 {@code Queue()} 写入的通道变量为权威依据（{@code ABANDONED}/{@code ANSWEREDTIME}），
 * AMI 事件（{@link QueueTransferListener} 聚合的 {@code AgentConnect}）作为变量不可读时的降级依据。
 * <br/>
 * <b>线程约束</b>：必须在 AGI 主线程调用——排队期间 AGI 通道被 {@code EXEC Queue} 占用，
 * 回切所需的 {@code EXEC AudioSocket} 只能在排队返回后由同一线程串行发起（AGI 命令通道互斥）。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeQueueTransfer {

    /** 通道变量不可读时，等待 AMI 事件补齐“坐席已接听”信号的宽限窗口（ms） */
    private static final long EVENT_GRACE_MS = 500L;

    /** 排队过程 AMI 事件跟踪器 */
    private final QueueTransferListener tracker;

    private final JpowerProperties jpowerProperties;
    private final AsteriskMediaProperties mediaProperties;

    /** 会话记录服务：转人工留痕，对齐同步拨号计划 {@code TransferGranter} 的 saveMessage 语义 */
    @Lazy
    @Autowired
    private IProcessService processService;

    /**
     * 执行一次转人工；结束后按 {@code request.resumeAfter()} 决定回切 AI 或收尾挂机。
     *
     * @param support AGI 支撑（须为持有当前通话的 AGI 线程上下文）
     * @param session 实时对话会话
     * @param request 转接请求（目标 + 超时 + 结束后是否回切 AI）
     * @return true=已回切，主循环继续等待；false=通道挂断/不回切/回切失败，主循环收尾
     */
    public boolean transfer(AgiSupport support, RealtimeCallSession session, TransferRequest request) {
        // 开始录音
        String monitorId = null;
        try {
            monitorId = support.mixMonitor(RecordUtil.getServerRecord());
        } catch (Exception e) {
            log.error("[Realtime] 转人工录音启动失败, channel={}", support.getName(), e);
        }
        TransferOutcome outcome = executeTransfer(support, request);
        // 停止录音
        try {
            if (Fc.isNotBlank(monitorId)) {
                support.setVariable(VariableNameEnum.TRANSFER_RECORD_ID.getName(), monitorId);
                support.stopMixMonitor(monitorId);
            }
        } catch (Exception e) {
            log.error("[Realtime] 转人工录音停止失败, channel={}", support.getName(), e);
        }

        log.info("[Realtime] 转人工结束, 目标={}, 结果={}, 状态={}, 坐席={}, 等待={}秒, 通话={}秒, 回切={}, {}, channel={}",
                request.target(), outcome.status(), outcome.queueStatus(), outcome.agent(),
                outcome.waitSeconds(), outcome.talkSeconds(), request.resumeAfter(), outcome.detail(), support.getName());
        // 会话记录留痕：无论成功/失败/通道挂断，每次转人工尝试都落库；置于 isHangup 判定之前，
        // 确保通道已挂断（CHANNEL_GONE）场景同样留痕（saveMessage 异步且仅依赖 uniqueId 查库，不依赖通道存活）
        saveTransferMessage(support, request, outcome, monitorId);
        if (support.isHangup()) {
            return false;
        }
        // resumeAfter=false：转接结束后不回切 AI，返回 false 让主循环收尾挂断
        if (!request.resumeAfter()) {
            log.info("[Realtime] 转接结束不回切 AI, 挂断通话, 目标={}, 结果={}, channel={}",
                    request.target(), outcome.status(), support.getName());
            return false;
        }
        if (!outcome.resumable()) {
            log.warn("[Realtime] 转人工不可回切, 结束会话, 结果={}, channel={}", outcome.status(), support.getName());
            return false;
        }
        return session.resumeAfterTransfer(outcome);
    }

    /**
     * 保存转人工会话记录（对齐同步拨号计划 {@code TransferGranter} 的留痕语义）：
     * 转人工环节无独立录音，pcm 传 null；content 按结果分类拼接人类可读描述。
     * 留痕失败不得影响转人工主流程（回切/收尾），故 catch 降级为告警。
     */
    private void saveTransferMessage(AgiSupport support, TransferRequest request, TransferOutcome outcome, String monitorId) {
        try {
            processService.saveMessage(support.getUniqueId(),
                    buildTransferContent(request, outcome), monitorId, CallMessageTypeEnum.TRANSFER);
        } catch (Exception e) {
            log.warn("[Realtime] 转人工会话记录保存失败, channel={}==>>{}", support.getName(), e.getMessage());
        }
    }

    /** 按转人工结果分类拼接会话记录描述文本（坐席组/坐席/等待/通话时长/失败原因） */
    private String buildTransferContent(TransferRequest request, TransferOutcome outcome) {
        String target = request.target();
        return switch (outcome.status()) {
            case ANSWERED -> "转接人工：成功-目标=" + target
                    + "-坐席=" + outcome.agent()
                    + "-等待=" + outcome.waitSeconds() + "秒"
                    + "-通话=" + outcome.talkSeconds() + "秒";
            case UNANSWERED -> "转接人工：失败-目标=" + target + "-坐席未接听"
                    + (Fc.isNotBlank(outcome.queueStatus()) ? "-状态=" + outcome.queueStatus() : "")
                    + "-等待=" + outcome.waitSeconds() + "秒";
            case CHANNEL_GONE -> "转接人工：通道挂断-目标=" + target
                    + (Fc.isNotBlank(outcome.detail()) ? "-" + outcome.detail() : "");
            case FAILED -> "转接人工：异常-目标=" + target
                    + (Fc.isNotBlank(outcome.detail()) ? "-" + outcome.detail() : "");
        };
    }

    /**
     * 执行转接并判定结果（异常一律转换为不可抛出的结果对象，保证主循环收尾路径唯一）：
     * 直呼分机走 {@code Dial(PJSIP/{endpoint})} 直接桥接，队列走 {@code Queue()} 排队。
     */
    private TransferOutcome executeTransfer(AgiSupport support, TransferRequest request) {
        String uniqueId = support.getUniqueId();
        TransferState state = tracker.arm(uniqueId);
        try {
            // EXEC Queue/Dial 同步阻塞直至转接结束；框架会先行释放 AudioSocket 媒体流，回切时按需重建
            int appResult = request.isDirectDial()
                    ? support.exec(SkillConstants.DIAL_APP, request.dialString(),
                            String.valueOf(request.ringTime()), SkillConstants.DIAL_OPTIONS)
                    : support.exec(SkillConstants.QUEUE_APP, request.queueName(), SkillConstants.QUEUE_OPTIONS,
                            SkillConstants.QUEUE_ARG_UNUSED, SkillConstants.QUEUE_ARG_UNUSED, String.valueOf(request.ringTime()));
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
    private TransferOutcome readOutcome(AgiSupport support, TransferState state, int appResult, TransferRequest request) {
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
    private TransferOutcome readDialOutcome(AgiSupport support, int appResult, TransferRequest request) {
        String dialStatus;
        try {
            dialStatus = support.getVariable(SkillConstants.VAR_DIAL_STATUS);
        } catch (Exception e) {
            log.warn("[Realtime] 直呼分机结果变量读取失败, channel={}==>>{}", support.getName(), e.getMessage());
            dialStatus = null;
        }
        boolean answered = SkillConstants.DIAL_STATUS_ANSWER.equalsIgnoreCase(dialStatus);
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
    private QueueVariables readVariables(AgiSupport support, TransferState state) {
        try {
            return new QueueVariables(true,
                    support.getVariable(SkillConstants.VAR_QUEUE_STATUS),
                    support.getVariable(SkillConstants.VAR_ABANDONED),
                    Fc.toInt(support.getVariable(SkillConstants.VAR_QUEUE_WAIT), state.getWaitSeconds()),
                    Fc.toInt(support.getVariable(SkillConstants.VAR_ANSWERED_TIME), 0));
        } catch (Exception e) {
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
