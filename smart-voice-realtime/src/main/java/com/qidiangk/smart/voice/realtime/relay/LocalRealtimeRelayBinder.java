package com.qidiangk.smart.voice.realtime.relay;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** 单进程不需要 Redis；与控制帧中继使用同一订阅/释放契约。 */
public final class LocalRealtimeRelayBinder implements RealtimeRelayBinder, AutoCloseable {
    private final ConcurrentHashMap<String, Consumer<RealtimeRelayMessage>> handlers = new ConcurrentHashMap<>();
    @Override public void subscribe(String channel, Consumer<RealtimeRelayMessage> handler) { handlers.put(channel, handler); }
    @Override public void publish(String channel, RealtimeRelayMessage message) {
        var handler = handlers.get(channel);
        if (handler != null) { handler.accept(message); }
    }
    @Override public void unsubscribe(String channel) { handlers.remove(channel); }
    @Override public void close() { handlers.clear(); }
}
