package com.qidiangk.smart.voice.realtime;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.exceptions.ExceptionUtil;
import com.qidiangk.smart.voice.realtime.media.RealtimeMedia;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.voice.realtime.transfer.RealtimeTransferExecutor;
import com.qidiangk.smart.voice.realtime.transfer.TransferOutcome;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 端对端实时对话会话调度器，在 AGI 线程上驱动会话直至通话结束。
 *
 * @author mr.g
 */
@Slf4j
@RequiredArgsConstructor
public class RealtimeSessionRunner {

    /** 单次信号等待上限（分钟），信号丢失兜底 */
    private static final long SIGNAL_WAIT_MINUTES = 1L;

    /** 转人工执行器，须在 AGI 主线程调用 */
    private final RealtimeTransferExecutor queueTransfer;

    /** 实时会话注册表 */
    private final RealtimeSessionRegistry sessionRegistry;

    /** 启动会话并阻塞驱动至通话结束 */
    public void run(AgiSupport support, RealtimeCallSession session, RealtimeMedia pipeline,
                    RealtimeSessionConfig config) {
        if (Thread.currentThread() != support.thread()) {
            throw new IllegalStateException("会话必须由 AGI 所有者线程驱动");
        }
        session.claimRunner();
        boolean registered = false;
        // 用户音频上送监听器（由管道持有，媒体流会话重建时自动重挂）
        Consumer<byte[]> userAudioListener = session::onUserAudio;
        TimeInterval interval = DateUtil.timer();
        try {
            // ── 0. 注册会话：外部接口据此定位本会话，走会话内挂机序列而非直接挂断通道 ──
            sessionRegistry.register(session);
            registered = true;
            if (support.isHangup() || session.isOver()) { return; }
            pipeline.prepare(support);
            // ── 1. 启动下行播放链路（播放器 + 匀速投喂器），挂接用户音频上送并启动会话 ──
            pipeline.startPlayback(session.getChannelName());
            pipeline.attachUserAudio(userAudioListener);
            session.openModel();
            if (support.isHangup() || session.isOver()) { return; }
            session.fireSessionStart();

            // ── 2. 主循环：单入口消费会话信号，分派等待 / 转人工 / 收尾 ──
            while (true) {
                SessionSignal signal;
                try {
                    signal = pipeline.awaitSignal(session, SIGNAL_WAIT_MINUTES, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    // 电话挂断时框架中断 AGI 线程，中断只用于唤醒本次等待，收到即进入收尾
                    break;
                }
                if (Fc.isNull(signal)) {
                    // 超时兜底：信号丢失时检查挂机，否则继续等待
                    if (support.isHangup() || session.isOver()) {
                        break;
                    }
                    continue;
                }
                if (signal == SessionSignal.OVER) {
                    // 模型连接关闭 / 出错 / 挂机后模型关闭：会话终止
                    break;
                }
                if (signal == SessionSignal.RECONNECT) {
                    if (!session.reconnectModel()) { break; }
                    continue;
                }
                // ── 2.1 转人工：Queue() 排队 → 判定结果 → 回切 AI 客服 ──
                // 坐席未接听/排队超时/坐席挂断均回切继续服务（返回 true 则主循环重新等待），
                // 通道已挂断或回切失败返回 false，主循环收尾
                TransferRequest transferRequest = session.takeTransferRequest();
                if (Fc.isNull(transferRequest) || session.isOver() || support.isHangup()) { break; }
                TransferOutcome outcome;
                try { outcome = queueTransfer.transfer(support, transferRequest); }
                catch (RuntimeException e) {
                    session.completeManagedTransfer(transferRequest, TransferOutcome.failed("转接执行异常"));
                    throw e;
                }
                session.completeManagedTransfer(transferRequest, outcome);
                if (support.isHangup() || session.isOver() || !transferRequest.resumeAfter()
                        || !outcome.resumable() || !session.resumeAfterTransfer(outcome)) {
                    break;
                }
            }

            // ── 3. 收尾汇总：先消费挂机中断，否则宿主取号码查库会被连接池判定为 interrupt 而失败 ──
            consumeHangupInterrupt();
            log.info("[Realtime] 端对端实时对话结束, 号码={}, provider={}, 时长={}, 通道已挂断={}, 会话已终止={}, 写入失败丢弃={}块/{}字节",
                    support.getPhone(), config.getProvider(), interval.intervalPretty(),
                    support.isHangup(), session.isOver(), session.getDroppedFrames(), session.getDroppedBytes());
        } catch (Exception e) {
            log.error("[Realtime] 端对端实时对话异常==>>{}", ExceptionUtil.stacktraceToString(e));
        } finally {
            // 挂机中断可能晚于会话信号到达（AMI 事件与主循环竞争），收尾的阻塞 IO 一律先消费中断标记
            consumeHangupInterrupt();
            // 未取得登记所有权时只释放本对象，不能挂断已有会话的电话通道。
            try {
                if (registered) { session.requestTerminalHangup(); }
            } finally {
                try {
                    pipeline.detachUserAudio();
                } finally {
                    try {
                        session.shutdown();
                    } finally {
                        try {
                            if (registered) { session.completeHangup(); }
                        } finally {
                            // 电话和媒体先完成本地收尾，Redis 目录清理不得阻塞挂机／音频关闭。
                            if (registered) { sessionRegistry.unregister(session); }
                        }
                    }
                }
            }
        }
    }

    /**
     * 消费挂机中断标记：框架以中断唤醒主循环等待，该信号在收尾阶段已用尽（挂机序列由会话自行执行）；
     * 收尾仍需阻塞 IO（结束日志取号码查库、Redis 目录释放、媒体流归还确认），
     * 带着中断标记会被 Druid／Lettuce 直接判定为中断而失败。
     */
    private static void consumeHangupInterrupt() {
        Thread.interrupted();
    }
}
