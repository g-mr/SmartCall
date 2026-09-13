package com.qidiangk.smart.aster.realtime.intercept;

import com.qidiangk.smart.aster.realtime.model.RealtimeSessionConfig;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 端对端实时对话上下文（会话级，跨轮次共享）
 * <br/>
 * 作为 {@link RealtimeTurnInterceptor} 拦截器的入参，承载：
 * <ul>
 *   <li>会话级信息：配置、通道名、业务自定义属性 {@link #attributes}</li>
 *   <li>当前轮次快照：用户文本、模型文本、模型音频留档数据、是否被打断</li>
 * </ul>
 * <b>注意</b>：轮次字段在每轮响应开始时被重置，拦截器若需跨轮次保留数据请写入 {@link #attributes}。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
public class TurnContext {

    /** 会话配置 */
    private final RealtimeSessionConfig config;

    /** 通道名（日志定位用） */
    private final String channelName;

    /** 轮次序号（自增） */
    private final AtomicLong turnSeq = new AtomicLong();

    /** 业务自定义属性（跨轮次共享，如情绪分析结果、意图标签等） */
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    /** 用户最后一句话 */
    private volatile String userText;

    /** 当前轮次模型应答文本 */
    private volatile String botText;

    /** 当前轮次模型音频留档数据（内存 PCM，与 botText 对应） */
    private volatile byte[] botAudio;

    /** 当前轮次响应是否被终止（用户打断/关键字拦截认领/技能播报抢断）：true 表示本轮文本音频为截断留档，不完整 */
    private volatile boolean interrupted;

    /** 会话播报句柄（会话绑定模型连接后由框架注入，拦截器认领关键字拦截后用它驱动播报） */
    private volatile RealtimeSpeaker speaker;

    /** 通话控制句柄（挂机/转人工，会话绑定模型连接后由框架注入，缺失时相关动作跳过） */
    private volatile RealtimeCallControl callControl;

    public TurnContext(RealtimeSessionConfig config, String channelName) {
        this.config = config;
        this.channelName = channelName;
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
}
