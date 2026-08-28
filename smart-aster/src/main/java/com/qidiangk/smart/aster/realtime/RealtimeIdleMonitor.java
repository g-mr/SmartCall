package com.qidiangk.smart.aster.realtime;

import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 静默监控器（厂商 + 模型 + 轮次检测模式中立）
 * <br/>
 * 在平台编排层以定时巡检实现“静默引导超时 + 静默提示挂机”，
 * 不依赖任何厂商原生静默能力（如 Omni server_vad 的 idle_timeout_ms），
 * 对 Omni/Audio/smart_turn 及未来接入的豆包、GPT 等 E2E 模型统一生效：
 * <ul>
 *   <li>用户与模型均静默超过 {@code idleTimeoutMs} → 回调 {@link Callback#onIdlePrompt} 播报引导语</li>
 *   <li>连续静默次数达到 {@code idleHangupCount} → 回调 {@link Callback#onIdleClosing} 播报结束语，
 *       播完（或兜底超时）后回调 {@link Callback#onIdleHangup} 挂断</li>
 *   <li>用户开口应答（有识别文本）→ {@link #onUserReply()} 连续静默计数清零</li>
 * </ul>
 * 配置校验：{@code idleTimeoutMs} 为 null 或 ≤0 视为整体禁用；
 * {@code idleHangupCount} 为 null 或 ≤0 视为只引导不挂机。
 * <br/>
 * <b>线程模型</b>：全部通话共享一个单线程巡检调度器，巡检任务仅做轻量状态检查，
 * 回调内的模型指令下发均为非阻塞 WebSocket 发送，不会拖慢节拍。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeIdleMonitor {

    /** 巡检节拍（ms） */
    private static final long TICK_MS = 500L;
    /** 结束语播报最长等待（ms），响应异常时兜底挂机 */
    private static final long CLOSING_MAX_WAIT_MS = 15_000L;

    /** 全部通话共享的巡检调度器（守护线程，任务轻量） */
    private static final ScheduledExecutorService SCHEDULER = ThreadUtil.createScheduledExecutor(1);

    /**
     * 静默事件回调（由编排层实现，把静默事件翻译为模型播报与挂机动作）
     */
    public interface Callback {

        /** 会话是否活跃（用户说话中 / 模型生成中 / 模型音频播放中），活跃期间不累计静默时长 */
        boolean isBusy();

        /** 活跃状态明细（结束语阶段诊断日志用，定位 busy 信号卡死源） */
        default String busyDetail() {
            return "";
        }

        /**
         * 静默超时（未达挂机阈值）：播报引导语
         *
         * @param idleCount 当前连续静默次数（从 1 开始）
         */
        void onIdlePrompt(int idleCount);

        /** 连续静默达到挂机阈值：播报结束语 */
        void onIdleClosing();

        /** 结束语播报完毕（或兜底超时）：执行挂机 */
        void onIdleHangup();
    }

    private final RealtimeSessionConfig config;
    private final Callback callback;
    private final String channelName;

    /** 巡检任务句柄（null 代表未启动或已停止） */
    private volatile ScheduledFuture<?> future;
    /** 最近一次活动时间（ms），任一方活跃即刷新 */
    private volatile long lastActivityAt;
    /** 连续静默次数（用户开口应答后清零） */
    private final AtomicInteger idleCount = new AtomicInteger();
    /** 进入结束语阶段的时间（ms），0 代表未进入 */
    private volatile long closingAt;
    /** 结束语阶段是否已观测到播报开始（据此判定“已播完”） */
    private volatile boolean closingBusySeen;
    /** 挂机动作是否已触发（巡检任务与兜底线程竞争，CAS 保证只触发一次） */
    private final AtomicBoolean hangupFired = new AtomicBoolean(false);

    public RealtimeIdleMonitor(RealtimeSessionConfig config, String channelName, Callback callback) {
        this.config = config;
        this.channelName = channelName;
        this.callback = callback;
    }

    /**
     * 启动巡检（幂等）；静默引导未启用时整体禁用，不产生任何调度
     */
    public void start() {
        if (!config.isIdleEnabled() || Fc.notNull(future)) {
            return;
        }
        lastActivityAt = System.currentTimeMillis();
        future = SCHEDULER.scheduleWithFixedDelay(this::safeTick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
        log.info("[IdleMonitor] 静默监控已启动, 超时={}ms, 挂机阈值={}, channel={}",
                config.getIdleTimeoutMs(), config.isIdleHangupEnabled() ? config.getIdleHangupCount() : "不挂机", channelName);
    }

    /**
     * 停止巡检（幂等），会话结束时调用
     */
    public void stop() {
        ScheduledFuture<?> f = future;
        future = null;
        if (Fc.notNull(f)) {
            f.cancel(false);
        }
    }

    /** 活动信号：刷新静默计时（事件驱动，弥补巡检节拍间隙） */
    public void touch() {
        lastActivityAt = System.currentTimeMillis();
    }

    /** 用户开口应答（有识别文本）：连续静默计数清零并刷新计时 */
    public void onUserReply() {
        idleCount.set(0);
        touch();
    }

    // ─────────────────────────── 巡检状态机 ───────────────────────────

    private void safeTick() {
        try {
            tick();
        } catch (Throwable e) {
            // 必须捕获 Throwable：Error 逃逸会静默取消整个周期任务，静默监控就此失效
            log.warn("[IdleMonitor] 静默巡检异常, channel={}==>>{}", channelName, e.getMessage(), e);
        }
    }

    private void tick() {
        if (hangupFired.get()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean busy = callback.isBusy();

        // 结束语阶段：观测到播报开始且已播完（或兜底超时）→ 挂机
        if (closingAt > 0) {
            // 绝对兜底优先于活跃判定：busy 信号异常恒真时也不能饿死挂机
            if (now - closingAt >= CLOSING_MAX_WAIT_MS) {
                fireHangup("结束语阶段等待超时(" + CLOSING_MAX_WAIT_MS + "ms), 强制挂机");
                return;
            }
            if (busy) {
                closingBusySeen = true;
                log.debug("[IdleMonitor] 结束语播报中, 已等待{}ms, {}, channel={}",
                        now - closingAt, callback.busyDetail(), channelName);
                return;
            }
            if (closingBusySeen) {
                fireHangup("结束语播报完毕");
            }
            return;
        }

        if (busy) {
            lastActivityAt = now;
            return;
        }
        if (now - lastActivityAt < config.getIdleTimeoutMs()) {
            return;
        }

        // 静默超时：复位计时防连续触发，再按连续次数决定引导或挂机
        lastActivityAt = now;
        int count = idleCount.incrementAndGet();
        if (config.isIdleHangupEnabled() && count >= config.getIdleHangupCount()) {
            closingAt = now;
            log.info("[IdleMonitor] 连续静默{}次达到挂机阈值, 播报结束语, channel={}", count, channelName);
            // 独立兜底线程：巡检任务被意外终止或调度线程被阻塞时，仍保证结束语阶段最终挂机
            ThreadUtil.execute(this::closingFallback);
            callback.onIdleClosing();
        } else {
            log.info("[IdleMonitor] 用户静默超时(第{}次), 播报引导语, channel={}", count, channelName);
            callback.onIdlePrompt(count);
        }
    }

    /**
     * 触发挂机（幂等，巡检任务与兜底线程仅一方成功）
     */
    private void fireHangup(String reason) {
        if (!hangupFired.compareAndSet(false, true)) {
            return;
        }
        stop();
        log.info("[IdleMonitor] {}, 执行挂机, channel={}", reason, channelName);
        callback.onIdleHangup();
    }

    /**
     * 结束语阶段兜底线程：与巡检任务互为冗余，期限后若仍未挂机则强制接管
     * <br/>
     * 巡检任务可能因 Error 逃逸被调度器静默取消、或共享调度线程被其他回调阻塞而停摆，
     * 本线程独立于调度器运行，保证挂机动作在期限内必然发生
     */
    private void closingFallback() {
        ThreadUtil.sleep(CLOSING_MAX_WAIT_MS + TICK_MS);
        // 已挂机或会话已外部停止（如用户先挂断）则不再动作
        if (hangupFired.get() || Fc.isNull(future)) {
            return;
        }
        log.warn("[IdleMonitor] 巡检未在期限内完成挂机(疑似巡检任务终止或 busy 信号卡死), 兜底线程接管, {}, channel={}",
                callback.busyDetail(), channelName);
        fireHangup("兜底线程强制挂机");
    }
}
