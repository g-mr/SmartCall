package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfigurations;
import java.util.UUID;
import java.util.concurrent.*;

/** 未接通外呼的有界内存快照；凭证不进入 AMI 变量、Redis 或磁盘。 */
public final class PendingConversations implements AutoCloseable {
    public static final String VARIABLE = "SMART_REALTIME_DIAL_ID";
    private record Pending(RealtimeSessionConfig config, long expiry) { }
    private final ConcurrentHashMap<String, Pending> calls = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanup;
    private final int maximum;
    public PendingConversations(int maximum) {
        if (maximum <= 0) { throw new IllegalArgumentException("外呼等待上限须为正数"); }
        this.maximum = maximum;
        cleanup = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon(true).name("realtime-outbound-cleanup").factory());
        cleanup.scheduleWithFixedDelay(() -> calls.entrySet().removeIf(e -> e.getValue().expiry() < System.currentTimeMillis()),
                1, 1, TimeUnit.SECONDS);
    }
    public synchronized String put(RealtimeSessionConfig config, int ringSeconds) {
        if (calls.size() >= maximum) { throw new IllegalStateException("未接通外呼已达上限"); }
        String id = UUID.randomUUID().toString();
        calls.put(id, new Pending(RealtimeSessionConfigurations.snapshot(config),
                System.currentTimeMillis() + (ringSeconds + 60L) * 1000));
        return id;
    }
    public RealtimeSessionConfig take(String id, String channelUniqueId) {
        if (!id.equals(channelUniqueId)) { throw new IllegalArgumentException("外呼配置与电话通道身份不符"); }
        var pending = calls.remove(id);
        if (pending == null || pending.expiry() < System.currentTimeMillis()) {
            throw new IllegalStateException("外呼配置已过期或已被消费");
        }
        return pending.config();
    }
    public void remove(String id) { calls.remove(id); }
    @Override public void close() { cleanup.shutdownNow(); calls.clear(); }
}
