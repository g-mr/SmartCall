package com.qidiangk.smart.voice.realtime.routing;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** 单进程无需 Redis。所有键仍包含租户和媒体域。 */
public class LocalSessionDirectory implements SessionDirectory {
    private final RealtimeNodeIdentity identity;
    private final ConcurrentHashMap<String, SessionDirectoryEntry> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> channels = new ConcurrentHashMap<>();

    public LocalSessionDirectory(RealtimeNodeIdentity identity) { this.identity = identity; }
    private SessionDirectoryKey key(String tenant) { return SessionDirectoryKey.of(identity, tenant); }

    public synchronized boolean register(SessionDirectoryEntry e) {
        String s = key(e.getTenant()).sessionKey(e.getSessionId());
        String c = key(e.getTenant()).channelKey(e.getChannelUniqueId());
        if (sessions.containsKey(s) || channels.containsKey(c)) { return false; }
        sessions.put(s, e);
        channels.put(c, e.getSessionId());
        return true;
    }

    public synchronized void release(SessionDirectoryEntry e) {
        if (sessions.remove(key(e.getTenant()).sessionKey(e.getSessionId()), e)) {
            channels.remove(key(e.getTenant()).channelKey(e.getChannelUniqueId()), e.getSessionId());
        }
    }

    public Optional<SessionDirectoryEntry> findBySession(String tenant, String sessionId) {
        return Optional.ofNullable(sessions.get(key(tenant).sessionKey(sessionId)));
    }

    public Optional<SessionDirectoryEntry> findByChannel(String tenant, String channelUniqueId) {
        String id = channels.get(key(tenant).channelKey(channelUniqueId));
        return id == null ? Optional.empty() : findBySession(tenant, id);
    }
}
