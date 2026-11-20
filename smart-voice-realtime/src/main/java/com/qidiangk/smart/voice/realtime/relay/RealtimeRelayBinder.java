package com.qidiangk.smart.voice.realtime.relay;

import java.util.function.Consumer;

/**
 * 每会话频道中继传输绑定（方案 §5.2 L334／L335）。抽象 Redis Pub/Sub 的订阅／发布／退订，作为<b>测试缝</b>（test seam）：
 * 生产用 {@link RedisRealtimeRelayBinder}（{@code RedisMessageListenerContainer}＋{@code StringRedisTemplate}），
 * 单测用进程内内存实现验证 holder↔owner 转发、X==Z 短路、seq 水位与“订阅先于发布”，无需真实 Redis。
 * <p>
 * channel 为完整频道名（{@code rt:{sessionId}:up}／{@code rt:{sessionId}:dn}）。
 *
 * @author mr.g
 */
public interface RealtimeRelayBinder {

    /**
     * 订阅频道；重复订阅同一 channel 以最新 handler 覆盖（幂等）。实现须保证<b>返回后订阅已生效</b>，
     * 以满足“订阅先于发布”的握手顺序（§5.2 L335：holder 先订阅 dn 再发布 ws.bound）。
     */
    void subscribe(String channel, Consumer<RealtimeRelayMessage> handler);

    /** 发布消息至频道（Redis Pub/Sub 至多一次投递，缺口由接收侧 seq→resync 兜底，§5.2 L335）。 */
    void publish(String channel, RealtimeRelayMessage message);

    /** 退订频道；幂等，频道无订阅时为空操作。 */
    void unsubscribe(String channel);
}
