package com.qidiangk.smart.voice.realtime.remoteagent;

import lombok.extern.slf4j.Slf4j;
import top.jpower.core.util.utils.Fc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * customize 每会话拨号器注册表（per-sessionId 旁路）。
 * <p>
 * 解耦「会话构造」与「真实 AGI 拨号能力注入」：{@link CustomizeRealtimeAdapter#createSession} 按
 * {@code config.getSessionId()} 解析拨号器，而真实拨号器（{@code AgiSupport}-backed）由 L7 控制面在派发前按 sessionId 注册——
 * 因 {@code RealtimeSessionConfig.copy()} 深拷贝阻断了会话对宿主 AGI 对象的活引用（方案 §6.2 L344「元数据不含 AGI 对象」），
 * 故经此按逻辑键的旁路注册表传递，而非塞进厂商中立配置。
 * <p>
 * 生命周期：L7 {@code ProcessServiceImpl} 派发前 {@link #register}、通话收尾 finally {@link #unregister}（防泄漏）；
 * 会话 {@code connect()} 经适配器 {@link #resolve} 取用。未注册即由会话转为明确异常快速失败，
 * 绝不静默跳过拨号导致 caller 永远接不进房间。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeRoomDialerRegistry implements AutoCloseable {

    private final Map<String, CustomizeRoomDialer> dialers = new ConcurrentHashMap<>();

    /** 注册某会话拨号器（派发前，L7 调用）。重复注册覆盖并告警（同一 sessionId 不应并发派发）。 */
    public void register(String sessionId, CustomizeRoomDialer dialer) {
        if (Fc.isBlank(sessionId) || dialer == null) {
            throw new IllegalArgumentException("远端上下文及会话 ID 不能为空");
        }
        var existing = dialers.putIfAbsent(sessionId, dialer);
        if (existing != null && existing != dialer) {
            throw new IllegalStateException("远端上下文重复注册");
        }
    }

    /** 解析某会话拨号器；未注册返回 {@code null}（由会话 {@code connect()} 转为明确异常）。 */
    public CustomizeRoomDialer resolve(String sessionId) {
        return Fc.isBlank(sessionId) ? null : dialers.get(sessionId);
    }

    /** 注销某会话拨号器（通话收尾，幂等）。 */
    public void unregister(String sessionId) {
        if (Fc.isBlank(sessionId)) {
            return;
        }
        if (dialers.remove(sessionId) != null) {
            log.debug("[CustomizeDialer] 注销拨号器: session={}", sessionId);
        }
    }

    public void unregister(String sessionId, CustomizeRoomDialer expected) { dialers.remove(sessionId, expected); }

    @Override public void close() {
        dialers.forEach((id, context) -> {
            if (dialers.remove(id, context)) {
                try { context.release(); }
                catch (RuntimeException failure) { log.warn("远端上下文收尾失败: session={}", id); }
            }
        });
    }
}
