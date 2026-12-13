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
 * 通过 Redisson 动态订阅和发布每个会话的 Redis 中继消息。
 * Spring 监听容器在退订后再次订阅时可能阻塞 AGI 线程。使用原生 {@link RTopic}，
 * 并用 {@link StringCodec} 保持与旧版本的 UTF-8 消息兼容。
 * 中继频道使用固定名称，发布和订阅须使用一致的 Redis 命名前缀。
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
			// 至多一次投递：发布失败不抛出、不阻塞通话，由接收侧 seq 缺口→resync 兜底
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

	@Override
	public void close() {
		for (String channel : java.util.List.copyOf(listenerIds.keySet())) {
			try {
				unsubscribe(channel);
			} catch (RuntimeException failure) {
				log.warn("中继订阅释放失败: channel={}", channel);
			}
		}
	}
}
