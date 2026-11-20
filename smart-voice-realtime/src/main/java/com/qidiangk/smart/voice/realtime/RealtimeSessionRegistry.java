package com.qidiangk.smart.voice.realtime;

import top.jpower.core.util.utils.Fc;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 实时通话会话注册表，按通道名索引在途会话，供外部接口定位并执行会话内挂机序列。
 *
 * @author mr.g
 */
public class RealtimeSessionRegistry {

    private final java.util.List<RealtimeSessionLifecycle> lifecycles;

    public RealtimeSessionRegistry() { this(java.util.List.of()); }

    public RealtimeSessionRegistry(java.util.List<RealtimeSessionLifecycle> lifecycles) {
        this.lifecycles = java.util.List.copyOf(lifecycles);
    }

    /** 通道名 → 在途实时会话 */
    private final ConcurrentMap<String, RealtimeCallSession> sessions = new ConcurrentHashMap<>();

    /** 注册会话（同一对象幂等，同通道拒绝重复登记） */
    public void register(RealtimeCallSession session) {
        if (Fc.isNull(session) || Fc.isBlank(session.getChannelName())) {
            throw new IllegalArgumentException("会话及通道名不能为空");
        }
        RealtimeCallSession existing = sessions.putIfAbsent(session.getChannelName(), session);
        if (existing != null && existing != session) {
            throw new IllegalStateException("同一通道已经注册实时会话");
        }
        if (existing == session) { return; }
        var registered = new java.util.ArrayList<RealtimeSessionLifecycle>();
        try {
            for (var lifecycle : lifecycles) {
                lifecycle.registered(session);
                registered.add(lifecycle);
            }
        } catch (RuntimeException error) {
            sessions.remove(session.getChannelName(), session);
            java.util.Collections.reverse(registered);
            for (var lifecycle : registered) {
                try { lifecycle.unregistered(session); }
                catch (RuntimeException cleanup) { error.addSuppressed(cleanup); }
            }
            throw error;
        }
    }

    /** 注销会话（仅当映射仍指向该会话时移除） */
    public void unregister(RealtimeCallSession session) {
        if (Fc.isNull(session) || Fc.isBlank(session.getChannelName())) {
            return;
        }
        if (sessions.remove(session.getChannelName(), session)) {
            RuntimeException failure = null;
            for (var lifecycle : lifecycles.reversed()) {
                try { lifecycle.unregistered(session); }
                catch (RuntimeException e) {
                    if (failure == null) { failure = e; } else { failure.addSuppressed(e); }
                }
            }
            if (failure != null) { throw failure; }
        }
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
