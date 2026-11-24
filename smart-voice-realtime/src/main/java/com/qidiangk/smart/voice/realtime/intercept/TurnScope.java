package com.qidiangk.smart.voice.realtime.intercept;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** 单次发言的提交资格与取消边界，不拥有业务执行器或厂商客户端。 */
public final class TurnScope implements AutoCloseable {
    public record Snapshot(String sessionId, long generation, String snapshotId, long utteranceId,
                           long turnSeq, String userText, String botText) { }

    private final Snapshot snapshot;
    private final long deadlineNanos;
    private final BooleanSupplier current;
    private final Consumer<Runnable> owner;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final List<Runnable> cancellations = new ArrayList<>();
    private final List<Future<?>> tasks = new ArrayList<>();

    @FunctionalInterface
    public interface Registration extends AutoCloseable {
        @Override void close();
    }

    public TurnScope(Snapshot snapshot, Duration lifetime, BooleanSupplier current, Consumer<Runnable> owner) {
        this.snapshot = Objects.requireNonNull(snapshot);
        if (lifetime.isNegative() || lifetime.isZero()) { throw new IllegalArgumentException("作用域期限必须为正数"); }
        this.deadlineNanos = System.nanoTime() + lifetime.toNanos();
        this.current = Objects.requireNonNull(current);
        this.owner = Objects.requireNonNull(owner);
    }

    public Snapshot snapshot() { return snapshot; }
    public boolean isValid() {
        return !closed.get() && System.nanoTime() - deadlineNanos < 0 && current.getAsBoolean();
    }

    /** 计算线程只能提交；真正执行时再次检查版本、发言和阶段。 */
    public void submit(Runnable action) {
        Objects.requireNonNull(action);
        if (!isValid()) { return; }
        try { owner.accept(() -> { if (isValid()) { action.run(); } }); }
        catch (RejectedExecutionException ignored) { close(); }
    }

    public <T extends Future<?>> T register(T task) {
        Objects.requireNonNull(task);
        boolean cancel;
        synchronized (cancellations) {
            tasks.removeIf(Future::isDone);
            cancel = !isValid() || tasks.size() >= 64;
            if (!cancel) { tasks.add(task); }
        }
        if (cancel) { task.cancel(true); }
        return task;
    }

    /** 返回注销句柄，已完成的资源可立即解除引用。 */
    public Registration onCancel(Runnable cancellation) {
        Objects.requireNonNull(cancellation);
        boolean cancel;
        synchronized (cancellations) {
            cancel = !isValid();
            if (!cancel) {
                if (cancellations.size() >= 64) {
                    cancel = true;
                } else { cancellations.add(cancellation); }
            }
        }
        if (cancel) { cancellation.run(); }
        return () -> { synchronized (cancellations) { cancellations.remove(cancellation); } };
    }

    /** 先撤销资格再发出取消；取消不保证第三方网络调用已经结束。 */
    @Override public void close() {
        if (!closed.compareAndSet(false, true)) { return; }
        List<Runnable> pending;
        List<Future<?>> pendingTasks;
        synchronized (cancellations) {
            pending = List.copyOf(cancellations);
            pendingTasks = List.copyOf(tasks);
            cancellations.clear();
            tasks.clear();
        }
        for (Future<?> task : pendingTasks) { task.cancel(true); }
        for (Runnable cancellation : pending) {
            try { cancellation.run(); } catch (RuntimeException ignored) { /* 其他任务仍须取消。 */ }
        }
    }
}
