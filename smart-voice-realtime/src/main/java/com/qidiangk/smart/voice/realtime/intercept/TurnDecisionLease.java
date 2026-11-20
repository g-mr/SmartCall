package com.qidiangk.smart.voice.realtime.intercept;

import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/** 异步纯判定的限时租约；只有 owner 确认仍有效后才执行获准动作。 */
public final class TurnDecisionLease implements AutoCloseable {
    private final TurnScope scope;
    private final long deadlineNanos;
    private final BiConsumer<Boolean, Runnable> completion;
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile Future<?> timeout;
    private volatile TurnScope.Registration registration;
    private final List<Future<?>> tasks = new ArrayList<>();

    public TurnDecisionLease(TurnScope scope, long deadlineNanos, ScheduledExecutorService scheduler,
                             BiConsumer<Boolean, Runnable> completion) {
        this.scope = Objects.requireNonNull(scope);
        this.deadlineNanos = deadlineNanos;
        this.completion = Objects.requireNonNull(completion);
        this.timeout = scheduler.schedule(this::pass, Math.max(0, deadlineNanos - System.nanoTime()),
                TimeUnit.NANOSECONDS);
        this.registration = scope.onCancel(this::close);
        if (closed.get()) { release(); }
    }

    public TurnScope.Snapshot snapshot() { return scope.snapshot(); }
    public boolean isHolding() { return !closed.get() && scope.isValid(); }
    public void pass() { complete(false, null); }

    /** 可接管，也可放行并执行已获准的旁路动作；重复及迟到结果均不能执行动作。 */
    public void complete(boolean claimed, Runnable approvedAction) {
        scope.submit(() -> {
            if (!closed.compareAndSet(false, true)) { return; }
            release();
            boolean timely = System.nanoTime() - deadlineNanos < 0;
            completion.accept(timely && claimed, timely ? approvedAction : null);
        });
    }

    public <T extends Future<?>> T register(T task) {
        Objects.requireNonNull(task);
        synchronized (tasks) {
            tasks.removeIf(Future::isDone);
            if (closed.get() || tasks.size() >= 64) { task.cancel(true); }
            else { tasks.add(task); }
        }
        return task;
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) { release(); }
    }

    private void release() {
        Future<?> scheduled = timeout;
        if (scheduled != null) { scheduled.cancel(false); }
        TurnScope.Registration registered = registration;
        if (registered != null) { registered.close(); }
        List<Future<?>> pending;
        synchronized (tasks) { pending = List.copyOf(tasks); tasks.clear(); }
        for (Future<?> task : pending) { task.cancel(true); }
    }
}
