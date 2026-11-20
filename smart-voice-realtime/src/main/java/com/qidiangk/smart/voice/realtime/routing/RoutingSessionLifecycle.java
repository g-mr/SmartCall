package com.qidiangk.smart.voice.realtime.routing;

import com.qidiangk.smart.voice.realtime.RealtimeCallSession;
import com.qidiangk.smart.voice.realtime.RealtimeSessionLifecycle;
import java.util.concurrent.ConcurrentHashMap;

/** 归属登记与清理由框架完成，宿主只提供中立的租户和业务标识。 */
public class RoutingSessionLifecycle implements RealtimeSessionLifecycle {
    private final SessionDirectory directory;
    private final RealtimeNodeIdentity identity;
    private final ConcurrentHashMap<String, SessionDirectoryEntry> owned = new ConcurrentHashMap<>();

    public RoutingSessionLifecycle(SessionDirectory directory, RealtimeNodeIdentity identity) {
        this.directory = directory; this.identity = identity;
    }

    public void registered(RealtimeCallSession s) {
        SessionDirectoryEntry entry = SessionDirectoryEntry.builder()
                .owner(identity.getNodeId()).bootId(identity.getBootId()).sessionId(s.getSessionId())
                .channelName(s.getChannelName()).channelUniqueId(s.getChannelUniqueId())
                .tenant(s.getTenant()).asteriskId(identity.getAsteriskId()).agentId(s.getAgentId())
                .registeredAt(System.currentTimeMillis()).build();
        if (!directory.register(entry)) { throw new IllegalStateException("实时会话归属登记失败"); }
        owned.put(s.getSessionId(), entry);
    }

    public void unregistered(RealtimeCallSession s) {
        SessionDirectoryEntry entry = owned.remove(s.getSessionId());
        if (entry != null) { directory.release(entry); }
    }
}
