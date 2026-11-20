package com.qidiangk.smart.voice.asterisk.agi.fastagi.support;

import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.HangupAction;
import org.asteriskjava.manager.response.ManagerResponse;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** 单通挂机协调：AMI 带外请求有期限，AGI 兜底只能由原通话线程认领。 */
@Slf4j
public final class AgiHangupController {
    private final AgiSupport support;
    private final ManagerConnection manager;
    private final long timeoutMs;
    private final AtomicReference<CompletableFuture<Boolean>> request = new AtomicReference<>();
    private final AtomicBoolean completed = new AtomicBoolean();

    public AgiHangupController(AgiSupport support, ManagerConnection manager) {
        this(support, manager, Duration.ofSeconds(5));
    }

    public AgiHangupController(AgiSupport support, ManagerConnection manager, Duration timeout) {
        this.support = Objects.requireNonNull(support);
        this.manager = manager;
        this.timeoutMs = Objects.requireNonNull(timeout).toMillis();
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("AMI 挂机期限必须为正数");
        }
    }

    /** 任意线程均可请求；重复请求不重复发送 AMI，响应回调不执行 AGI 命令。 */
    public void request() {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        if (!request.compareAndSet(null, result)) {
            return;
        }
        result.completeOnTimeout(false, timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
        if (manager == null || support.isHangup()) {
            result.complete(support.isHangup());
            return;
        }
        try {
            Thread.ofVirtual().name("agi-ami-hangup").start(() -> {
                if (result.isDone()) {
                    return;
                }
                try {
                    manager.sendAction(new HangupAction(support.getName()),
                            response -> result.complete(success(response)));
                } catch (Exception e) {
                    result.complete(false);
                    log.warn("AMI 挂机请求失败[通道={}, error={}]", support.getUniqueId(), e.getClass().getSimpleName());
                }
            });
        } catch (RuntimeException e) {
            result.complete(false);
        }
    }

    /** 原 AGI 线程在退出服务前调用。迟到 AMI 回调不能重复触发兜底。 */
    public void completeOnOwnerThread() {
        if (Thread.currentThread() != support.thread()) {
            throw new IllegalStateException("AGI 挂机收尾只能由所属通话线程执行");
        }
        CompletableFuture<Boolean> pending = request.get();
        if (pending == null || !completed.compareAndSet(false, true)) {
            return;
        }
        // join 不丢失中断标记；最终 AGI 释放等待由 AgiSupport 有界执行。
        boolean amiSucceeded = pending.join();
        if (!amiSucceeded && !support.isHangup()) {
            boolean interrupted = Thread.interrupted();
            try {
                support.hangup();
            } finally {
                if (interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static boolean success(ManagerResponse response) {
        if (response == null) {
            return false;
        }
        if ("Success".equalsIgnoreCase(response.getResponse())) {
            return true;
        }
        String message = response.getMessage();
        return "Error".equalsIgnoreCase(response.getResponse()) && message != null
                && message.toLowerCase(Locale.ROOT).contains("does not exist");
    }
}
