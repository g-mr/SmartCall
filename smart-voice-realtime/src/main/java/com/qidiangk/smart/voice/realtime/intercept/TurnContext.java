package com.qidiangk.smart.voice.realtime.intercept;

import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 端对端实时对话上下文，承载会话级信息和当前轮次快照，跨轮次数据请写入 attributes。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class TurnContext {

	private static final JsonMapper SNAPSHOTS = JsonMapper.builder().findAndAddModules().build();

	/** 会话配置 */
	private final RealtimeSessionConfig config;

	/** 通道名（日志定位用） */
	private final String channelName;

	/** 轮次序号（自增） */
	private final AtomicLong turnSeq = new AtomicLong();

	/** 与响应计数独立的用户发言标识。 */
	private volatile long utteranceId;
	private volatile long startedAt;
	private volatile int transferCount;

	/** 当前发言的异步提交资格；响应创建不会更换此作用域。 */
	private volatile TurnScope scope;

	/** 业务自定义属性（跨轮次共享，如情绪分析结果、意图标签等） */
	private final Map<String, Object> attributes = new ConcurrentHashMap<>();

	/** 用户最后一句话 */
	private volatile String userText;

	/** 当前轮次模型应答文本 */
	private volatile String botText;

	/** 当前轮次模型音频留档数据（内存 PCM，与 botText 对应） */
	private volatile byte[] botAudio;

	/** 当前轮次响应是否被终止（打断/拦截认领/技能抢断） */
	private volatile boolean interrupted;

	/** 会话播报句柄（会话绑定模型连接后由框架注入，拦截器认领关键字拦截后用它驱动播报） */
	private volatile RealtimeSpeaker speaker;

	/** 通话控制句柄（挂机/转人工，会话绑定模型连接后由框架注入，缺失时相关动作跳过） */
	private volatile RealtimeCallControl callControl;

	/** 收号句柄（DTMF 按键接收，会话绑定模型连接后由框架注入，缺失时收号节点跳过） */
	private volatile RealtimeDigitReceiver digitReceiver;

	/** 会话对话历史（角色前缀文本，滚动保留最近 20 条，供意图/提取等模型节点自动携带上下文） */
	private final Deque<String> dialogue = new ArrayDeque<>();

	private static final int DIALOGUE_MAX = 20;

	public TurnContext(RealtimeSessionConfig config, String channelName) {
		this.config = config;
		this.channelName = channelName;
	}

	/** 独立计算／终结快照；属性按 JSON 值复制，不携带活跃的电话控制句柄。 */
	public TurnContext detachedCopy() {
		TurnContext copy = new TurnContext(config.copy(), channelName);
		copy.turnSeq.set(turnSeq.get());
		copy.utteranceId = utteranceId;
		copy.startedAt = startedAt;
		copy.transferCount = transferCount;
		copy.userText = userText;
		copy.botText = botText;
		copy.botAudio = botAudio == null ? null : botAudio.clone();
		copy.interrupted = interrupted;
		synchronized (dialogue) {
			copy.dialogue.addAll(dialogue);
		}
		Map<String, Object> values = SNAPSHOTS.convertValue(attributes, new TypeReference<Map<String, Object>>() {
		});
		copy.attributes.putAll(values);
		return copy;
	}

	/** 新一轮响应开始，复位轮次快照 */
	public void beginTurn() {
		turnSeq.incrementAndGet();
		this.botText = null;
		this.botAudio = null;
		this.interrupted = false;
	}

	/** 读取业务属性 */
	@SuppressWarnings("unchecked")
	public <T> T attr(String key) {
		return (T) attributes.get(key);
	}

	/** 写入业务属性 */
	public TurnContext attr(String key, Object value) {
		if (key != null && value != null) {
			attributes.put(key, value);
		}
		return this;
	}

	/** 追加一条对话历史（控制线程写入，业务线程读取快照） */
	public void appendDialogue(String role, String text) {
		if (text == null || text.isBlank()) {
			return;
		}
		synchronized (dialogue) {
			dialogue.addLast("【" + role + "】：" + text);
			while (dialogue.size() > DIALOGUE_MAX) {
				dialogue.removeFirst();
			}
		}
	}

	/** 对话历史快照（旧→新） */
	public List<String> dialogueSnapshot() {
		synchronized (dialogue) {
			return new ArrayList<>(dialogue);
		}
	}
}
