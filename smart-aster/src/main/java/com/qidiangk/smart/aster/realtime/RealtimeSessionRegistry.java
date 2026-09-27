package com.qidiangk.smart.aster.realtime;

import org.springframework.stereotype.Component;
import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 实时通话会话注册表：按通道名索引在途的 {@link RealtimeCallSession}。
 * <br/>
 * 外部接口（如 REST 挂断 {@code /call/hangup/{endpointId}}）据此定位到具体会话，走会话内的挂机序列
 * （先切断音频投喂链路再 AMI 带外异步挂机），而非直接挂断通道——后者不会通知会话，投喂器仍会向已关闭的
 * AudioSocket 补帧刷屏，且真正的资源释放要等框架中断 AGI 线程后才发生，表现为“挂机延迟”。
 * <p>
 * 会话由 {@link RealtimeSessionRunner#run} 在启动时注册、结束时注销，键为通道名（{@code PJSIP/xxx-xxxx}），
 * 与 {@code AsteriskChannel#getName()} 一致。底层为 {@link ConcurrentHashMap}，注册/注销/查询均线程安全。
 *
 * @author mr.g
 */
@Component
public class RealtimeSessionRegistry {

    /** 通道名 → 在途实时会话 */
    private final ConcurrentMap<String, RealtimeCallSession> sessions = new ConcurrentHashMap<>();

    /**
     * 注册会话（幂等：同通道名后注册者覆盖前者）
     */
    public void register(RealtimeCallSession session) {
        if (Fc.isNull(session) || Fc.isBlank(session.getChannelName())) {
            return;
        }
        sessions.put(session.getChannelName(), session);
    }

    /**
     * 注销会话（仅当映射仍指向该会话时移除，避免误删同通道名的新会话）
     */
    public void unregister(RealtimeCallSession session) {
        if (Fc.isNull(session) || Fc.isBlank(session.getChannelName())) {
            return;
        }
        sessions.remove(session.getChannelName(), session);
    }

    /**
     * 按通道名查询在途会话
     *
     * @return 命中的会话；无实时会话（如普通 IVR 通话或已注销）时返回 {@code null}
     */
    public RealtimeCallSession get(String channelName) {
        return Fc.isBlank(channelName) ? null : sessions.get(channelName);
    }
}
