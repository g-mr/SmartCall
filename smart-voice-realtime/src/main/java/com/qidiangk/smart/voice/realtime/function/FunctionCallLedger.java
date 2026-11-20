package com.qidiangk.smart.voice.realtime.function;

import com.qidiangk.smart.voice.realtime.intercept.TurnScope;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** owner 串行访问的工具账本，绑定发起连接；业务回调仅提交不可变结果。 */
public final class FunctionCallLedger {
    private record Key(long generation, String callId) { }
    private record Result(String output, boolean triggerResponse) { }
    private static final int MAX_CALLS = 1024;
    private final Map<Key, Invocation> calls = new HashMap<>();
    private final ScheduledExecutorService scheduler;
    private final long timeoutMs;

    public FunctionCallLedger(ScheduledExecutorService scheduler, long timeoutMs) {
        if (timeoutMs <= 0) { throw new IllegalArgumentException("工具期限必须为正数"); }
        this.scheduler = Objects.requireNonNull(scheduler);
        this.timeoutMs = timeoutMs;
    }

    public void invoke(FunctionCallRequest request, TurnScope scope, RealtimeModelSession origin,
                       Consumer<Consumer<FunctionCallResult>> handler) {
        if (!scope.isValid()) { return; }
        String callId = request.getCallId();
        if (callId == null || callId.isBlank() || callId.length() > 256
                || request.getName() == null || request.getName().isBlank() || request.getName().length() > 128
                || (request.getArguments() != null && request.getArguments().length() > 65_536)) {
            throw new IllegalArgumentException("工具请求标识或参数长度非法");
        }
        Key key = new Key(scope.snapshot().generation(), callId);
        String signature = digest(request.getName() + "\u0000" + Objects.toString(request.getArguments(), "{}"));
        Invocation existing = calls.get(key);
        if (existing != null) {
            if (!existing.signature.equals(signature)) {
                throw new IllegalArgumentException("同一工具调用标识携带了不同参数");
            }
            // 完成结果可重发，但不得再次触发模型续答；执行中的重复消息不重复调用业务。
            if (existing.result != null && existing.scope.isValid() && !existing.origin.isClosed()) {
                existing.origin.submitFunctionResult(callId, existing.result.output(), false);
            }
            return;
        }
        // 整通限额，不能逐出旧幂等键后允许相同 callId 再次产生副作用。
        if (calls.size() >= MAX_CALLS) { throw new IllegalStateException("整通工具调用数量超限"); }
        Invocation invocation = new Invocation(callId, signature, scope, origin,
                System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs));
        calls.put(key, invocation);
        invocation.timeout = scheduler.schedule(
                () -> invocation.submit(new Result("{\"error\":\"tool_timeout\"}", true)),
                timeoutMs, TimeUnit.MILLISECONDS);
        invocation.registration = scope.onCancel(() -> invocation.timeout.cancel(false));
        try {
            handler.accept(value -> {
                Result result = value == null || !callId.equals(value.getCallId()) || value.getOutput() == null
                        || value.getOutput().length() > 65_536
                        ? new Result("{\"error\":\"invalid_tool_result\"}", true)
                        : new Result(value.getOutput(), value.isTriggerResponse());
                invocation.submit(result);
            });
        } catch (Exception failure) {
            invocation.submit(new Result("{\"error\":\"tool_execution_failed\"}", true));
        }
    }

    private static String digest(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static final class Invocation {
        final String callId;
        final String signature;
        final TurnScope scope;
        final RealtimeModelSession origin;
        final long deadlineNanos;
        Future<?> timeout;
        TurnScope.Registration registration;
        Result result;

        Invocation(String callId, String signature, TurnScope scope, RealtimeModelSession origin, long deadlineNanos) {
            this.callId = callId;
            this.signature = signature;
            this.scope = scope;
            this.origin = origin;
            this.deadlineNanos = deadlineNanos;
        }

        void submit(Result value) {
            scope.submit(() -> {
                if (result != null) { return; }
                result = System.nanoTime() - deadlineNanos >= 0
                        ? new Result("{\"error\":\"tool_timeout\"}", true) : value;
                if (timeout != null) { timeout.cancel(false); }
                if (registration != null) { registration.close(); }
                if (!origin.isClosed()) {
                    origin.submitFunctionResult(callId, result.output(), result.triggerResponse());
                }
            });
        }
    }
}
