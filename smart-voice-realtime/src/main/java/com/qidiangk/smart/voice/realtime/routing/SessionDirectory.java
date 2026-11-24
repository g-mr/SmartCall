package com.qidiangk.smart.voice.realtime.routing;

import java.util.Optional;

/** 会话归属目录；存储实现及租约维护由自动配置选择。 */
public interface SessionDirectory {
    boolean register(SessionDirectoryEntry entry);
    void release(SessionDirectoryEntry entry);
    Optional<SessionDirectoryEntry> findBySession(String tenant, String sessionId);
    Optional<SessionDirectoryEntry> findByChannel(String tenant, String channelUniqueId);
}
