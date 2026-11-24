package com.qidiangk.smart.voice.realtime.relay;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import top.jpower.core.util.utils.Fc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * {@link RealtimeRelayBinder} 的 Redis Pub/Sub 生产实现（方案 §5.2 L334／L335）。用 Redisson 原生 {@link RTopic}
 * （{@link StringCodec}）做运行时<b>动态</b>订阅／退订与发布：每会话频道随绑定增删，不用启动期静态 {@code @RedisTopic}；
 * 信封以 JSON 文本传输（与 {@code RedisSessionDirectory} 同选型，便于排障与多语言互通）。
 * <p>
 * <b>不复用 jpower 共享的 {@code redisContainer}（{@code RedisMessageListenerContainer}）</b>：其底层为 Redisson 连接工厂，
 * 运行期 {@code addMessageListener}／{@code removeMessageListener} 动态增删订阅会<b>阻塞调用线程</b>——首次订阅尚可，
 * 一旦经历「退订后再订阅」即卡死（实机阶段7：第二通电话 {@code bindOwner} 订阅 up 把 AGI 线程拖死，会话停在目录登记之后、
 * 再不下发 hello）。Redisson 原生 {@code RTopic} 订阅是异步的、增删不阻塞，故改用之。{@link StringCodec} 令频道名与消息体
 * 均为裸 UTF-8 文本，与 {@code StringRedisTemplate#convertAndSend} 的发布格式逐字节兼容（滚动升级期新旧实例可互通）。
 * <p>
 * ponytail: 依赖本仓库无 {@code RedisPrefixHandler} bean（前缀禁用）——频道名按裸串编解码，仅在前缀禁用时发布／订阅 channel 名
 * 一致（同 {@code RedisSessionDirectory} 的既有假设）；若日后启用应用级 Redis 前缀，须统一发布／订阅 channel 序列化，否则订阅端
 * 加前缀而发布端不加将收不到消息。真实多实例下的 publish/subscribe 投递一致性须在真实 Redis 验证（阶段7）。
 *
 * @author mr.g
 */
@Slf4j
public class RedisRealtimeRelayBinder implements RealtimeRelayBinder, AutoCloseable {

    private final RedissonClient redisson;

    /** 每频道当前 RTopic 监听器 id；退订须以同名 topic＋该 id 调 {@code removeListener}，故留存。 */
    private final Map<String, Integer> listenerIds = new ConcurrentHashMap<>();

    public RedisRealtimeRelayBinder(RedissonClient redisson) {
        this.redisson = redisson;
    }

    @Override
    public void subscribe(String channel, Consumer<RealtimeRelayMessage> handler) {
        if (Fc.isBlank(channel) || Fc.isNull(handler)) {
            return;
        }
        unsubscribe(channel); // 幂等：以最新 handler 覆盖旧订阅
        RTopic topic = redisson.getTopic(channel, StringCodec.INSTANCE);
        int id = topic.addListener(String.class, (ch, json) -> {
            try {
                handler.accept(JSONUtil.toBean(json, RealtimeRelayMessage.class));
            } catch (Exception e) {
                // 单条消息解析／处理失败不影响订阅本身；缺口由 seq→resync 兜底
                log.warn("[Relay] 中继消息处理失败: channel={} err={}", channel, e.toString());
            }
        });
        listenerIds.put(channel, id);
        log.debug("[Relay] 已订阅中继频道: {}", channel);
    }

    @Override
    public void publish(String channel, RealtimeRelayMessage message) {
        if (Fc.isBlank(channel) || Fc.isNull(message)) {
            return;
        }
        try {
            redisson.getTopic(channel, StringCodec.INSTANCE).publish(JSONUtil.toJsonStr(message));
        } catch (Exception e) {
            // 至多一次投递（§5.2 L335）：发布失败不抛出、不阻塞通话，由接收侧 seq 缺口→resync 兜底
            log.warn("[Relay] 中继消息发布失败: channel={} seq={} err={}", channel, message.getSeq(), e.toString());
        }
    }

    @Override
    public void unsubscribe(String channel) {
        if (Fc.isBlank(channel)) {
            return;
        }
        Integer id = listenerIds.remove(channel);
        if (Fc.notNull(id)) {
            redisson.getTopic(channel, StringCodec.INSTANCE).removeListener(id);
            log.debug("[Relay] 已退订中继频道: {}", channel);
        }
    }

    @Override public void close() {
        for (String channel : java.util.List.copyOf(listenerIds.keySet())) {
            try { unsubscribe(channel); }
            catch (RuntimeException failure) { log.warn("中继订阅释放失败: channel={}", channel); }
        }
    }
}
