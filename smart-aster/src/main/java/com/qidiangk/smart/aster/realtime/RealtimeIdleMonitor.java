package com.qidiangk.smart.aster.realtime;

import cn.hutool.core.thread.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 会话巡检心跳器（厂商 + 模型中立）
 * <br/>
 * 只产生心跳、不执行任何业务动作：每隔 {@code tickMs} 向会话的单线程控制事件循环投递一个
 * {@link SessionEvent.IdleTick}，静默判定、引导播报、结束语收尾、挂机等决策全部在控制线程内完成
 * （见 {@code RealtimeCallSession}）。心跳动作仅做一次微秒级事件入队，绝不阻塞，节拍恒定。
 *
 * @author mr.g
 */
@Slf4j
public class RealtimeIdleMonitor {

    /** 巡检节拍（ms） */
    public static final long TICK_MS = 500L;

    /** 全部通话共享的心跳调度池（守护线程，任务仅做一次事件入队，绝不阻塞） */
    private static final ScheduledExecutorService SCHEDULER = ThreadUtil.createScheduledExecutor(4);

    private final long tickMs;
    private final String channelName;
    /** 心跳动作：向会话控制事件循环投递 IdleTick（由会话注入，本身只是入队，不阻塞） */
    private final Runnable onTick;

    /** 巡检任务句柄（null 代表未启动或已停止） */
    private volatile ScheduledFuture<?> future;

    public RealtimeIdleMonitor(String channelName, Runnable onTick) {
        this(TICK_MS, channelName, onTick);
    }

    public RealtimeIdleMonitor(long tickMs, String channelName, Runnable onTick) {
        this.tickMs = tickMs;
        this.channelName = channelName;
        this.onTick = onTick;
    }

    /**
     * 启动心跳（幂等）。会话进入 CONVERSING 即启动，转人工让出通道时停止，回切后换新实例重启。
     */
    public void start() {
        if (Fc.notNull(future)) {
            return;
        }
        future = SCHEDULER.scheduleWithFixedDelay(this::safeTick, tickMs, tickMs, TimeUnit.MILLISECONDS);
        log.debug("[IdleMonitor] 巡检心跳已启动, 节拍={}ms, channel={}", tickMs, channelName);
    }

    /**
     * 停止心跳（幂等）。
     */
    public void stop() {
        ScheduledFuture<?> f = future;
        future = null;
        if (Fc.notNull(f)) {
            f.cancel(false);
        }
    }

    /**
     * 心跳体：仅投递事件，catch Throwable 防止任何异常静默取消整个周期任务。
     */
    private void safeTick() {
        try {
            onTick.run();
        } catch (Throwable e) {
            log.warn("[IdleMonitor] 巡检心跳投递异常, channel={}==>>{}", channelName, e.getMessage());
        }
    }
}
