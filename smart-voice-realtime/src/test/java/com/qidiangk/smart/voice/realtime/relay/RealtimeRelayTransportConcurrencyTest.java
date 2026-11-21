package com.qidiangk.smart.voice.realtime.relay;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class RealtimeRelayTransportConcurrencyTest {
    private static final RealtimeRelayBinder UNUSED_BINDER = new RealtimeRelayBinder() {
        public void subscribe(String channel, Consumer<RealtimeRelayMessage> handler) { }
        public void unsubscribe(String channel) { }
        public void publish(String channel, RealtimeRelayMessage message) {
            throw new AssertionError("A local relay must not publish to Redis");
        }
    };

    @Test(timeout = 5000)
    public void concurrentLocalCallbacksStayInPublicationOrder() throws Exception {
        for (boolean up : List.of(true, false)) {
            var relay = new RealtimeRelayTransport(UNUSED_BINDER);
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var delivered = new CopyOnWriteArrayList<String>();
            var resyncs = new AtomicInteger();
            Consumer<RealtimeRelayMessage> handler = message -> {
                if (message.getPayload().equals("first")) {
                    entered.countDown();
                    try {
                        if (!release.await(2, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("test callback timed out");
                        }
                    } catch (InterruptedException error) {
                        throw new RuntimeException(error);
                    }
                }
                delivered.add(message.getPayload());
            };
            relay.bindOwner("test", 0, handler, resyncs::incrementAndGet);
            relay.bindHolder("test", 0, handler, resyncs::incrementAndGet);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var first = pool.submit(() -> publish(relay, up, "first"));
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                try {
                    pool.submit(() -> publish(relay, up, "second")).get(2, TimeUnit.SECONDS);
                    assertTrue("second must not overtake an active callback", delivered.isEmpty());
                } finally {
                    release.countDown();
                }
                first.get(2, TimeUnit.SECONDS);
            }
            assertEquals(List.of("first", "second"), delivered);
            assertEquals(0, resyncs.get());
        }
    }

    @Test(timeout = 5000)
    public void reentrantOwnerHolderMessagesDrainWithoutNestedCallbacks() {
        var relay = new RealtimeRelayTransport(UNUSED_BINDER);
        var delivered = new ArrayList<String>();
        relay.bindOwner("test", 0, message -> {
            delivered.add(message.getPayload());
            if (message.getPayload().equals("request")) {
                relay.publishDn("test", 1, "decision");
                delivered.add("owner callback completed");
            }
        }, null);
        relay.bindHolder("test", 0, message -> {
            delivered.add(message.getPayload());
            relay.publishUp("test", 1, "ack");
        }, null);
        relay.publishUp("test", 1, "request");
        assertEquals(List.of("request", "owner callback completed", "decision", "ack"), delivered);
    }

    private static void publish(RealtimeRelayTransport relay, boolean up, String text) {
        if (up) relay.publishUp("test", 1, text);
        else relay.publishDn("test", 1, text);
    }
}
