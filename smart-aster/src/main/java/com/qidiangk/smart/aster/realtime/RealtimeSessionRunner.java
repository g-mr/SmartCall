package com.qidiangk.smart.aster.realtime;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.exceptions.ExceptionUtil;
import com.qidiangk.smart.aster.realtime.media.RealtimeMediaPipeline;
import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.aster.realtime.transfer.RealtimeQueueTransfer;
import com.qidiangk.smart.aster.realtime.transfer.TransferRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 端对端实时对话会话调度器：在 AGI 线程上驱动会话直至通话结束
 * <br/>
 * <b>阻塞方法，禁止异步调用</b>：{@code AgiScript.service()} 一返回 Asterisk 即关闭 AGI 连接并接管通道，
 * 会话调度必须占住 AGI 线程（见 {@code AgiAbstractScript#service} 的同步契约）。
 * <br/>
 * 主循环为单入口信号分派：会话内部各事件源向 {@link RealtimeCallSession} 投递 {@link SessionSignal}，
 * 本类单一消费并据此决定继续等待、执行转人工还是收尾；排队与回切必须在 AGI 线程执行——
 * {@code EXEC Queue} 与回切重建的 AudioSocket 都要独占 AGI 命令通道，跨线程发起会互相阻塞。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeSessionRunner {

    /** 单次信号等待上限（分钟）：仅作信号丢失兜底，正常运行期间线程全程休眠，无轮询开销 */
    private static final long SIGNAL_WAIT_MINUTES = 1L;

    /** 转人工执行器（Queue() 排队 + 结果判定 + 回切 AI 客服，须在 AGI 主线程调用） */
    private final RealtimeQueueTransfer queueTransfer;

    /** 实时会话注册表：按通道名索引在途会话，供外部接口（如 REST 挂断）定位并走会话内挂机序列 */
    private final RealtimeSessionRegistry sessionRegistry;

    /**
     * 启动会话并阻塞驱动至通话结束（启动播放链路 → 单入口信号主循环 → 释放资源）
     *
     * @param support  AGI 支撑（持有通道，本方法运行在其 AGI 线程上）
     * @param session  通话会话（运行时状态 + 事件编排）
     * @param pipeline 媒体流管道
     * @param config   会话配置（结束日志用）
     */
    public void run(AgiSupport support, RealtimeCallSession session, RealtimeMediaPipeline pipeline,
                    RealtimeSessionConfig config) {
        // 用户音频上送监听器（由管道持有，媒体流会话重建时自动重挂）
        Consumer<byte[]> userAudioListener = session::onUserAudio;
        TimeInterval interval = DateUtil.timer();
        try {
            // ── 0. 注册会话：外部接口据此定位本会话，走会话内挂机序列而非直接挂断通道 ──
            sessionRegistry.register(session);
            // ── 1. 启动下行播放链路（播放器 + 匀速投喂器），挂接用户音频上送并启动会话 ──
            pipeline.startPlayback(session.getChannelName());
            pipeline.attachUserAudio(userAudioListener);
            session.fireSessionStart();

            // ── 2. 主循环：单入口消费会话信号，分派等待 / 转人工 / 收尾 ──
            while (true) {
                SessionSignal signal;
                try {
                    signal = session.takeSignal(SIGNAL_WAIT_MINUTES, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    // 电话挂断时框架中断 AGI 线程，直接进入收尾
                    break;
                }
                if (Fc.isNull(signal)) {
                    // 超时兜底：信号丢失时检查挂机，否则继续等待
                    if (support.isHangup()) {
                        break;
                    }
                    continue;
                }
                if (signal == SessionSignal.OVER) {
                    // 模型连接关闭 / 出错 / 挂机后模型关闭：会话终止
                    break;
                }
                // ── 2.1 转人工：Queue() 排队 → 判定结果 → 回切 AI 客服 ──
                // 坐席未接听/排队超时/坐席挂断均回切继续服务（返回 true 则主循环重新等待），
                // 通道已挂断或回切失败返回 false，主循环收尾
                TransferRequest transferRequest = session.takeTransferRequest();
                if (Fc.isNull(transferRequest) || !queueTransfer.transfer(support, session, transferRequest)) {
                    break;
                }
            }

            log.info("[Realtime] 端对端实时对话结束, 号码={}, provider={}, 时长={}, 挂断={}, 错误={}, 写入失败丢弃={}块/{}字节",
                    support.getPhone(), config.getProvider(), interval.intervalPretty(),
                    support.isHangup(), session.isOver(), session.getDroppedFrames(), session.getDroppedBytes());
        } catch (Exception e) {
            log.error("[Realtime] 端对端实时对话异常==>>{}", ExceptionUtil.stacktraceToString(e));
        } finally {
            // ── 3. 释放资源：注销会话 -> 停止音频上送 -> 停止投喂/播放 -> 关闭模型连接（媒体流会话由框架随通话统一关闭） ──
            sessionRegistry.unregister(session);
            pipeline.detachUserAudio();
            session.shutdown();
        }
    }
}
