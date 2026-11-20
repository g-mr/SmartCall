package com.qidiangk.smart.voice.realtime.routing;

import java.util.HashMap;
import java.util.Map;

/** 进程内并发去重；执行中条目不淘汰，重启由 bootId 阻断旧命令。 */
final class CommandLedger {
    static final class Entry {
        final String digest;
        final String tenant;
        final String session;
        volatile RealtimeCommandResult result;
        volatile long finishedAt;
        Entry(RealtimeCommand cmd) {
            digest = RealtimeCommandSignature.bodyDigest(cmd);
            tenant = cmd.getTenant(); session = cmd.getSessionId();
            result = RealtimeCommandResult.accepted(cmd.getCommandId());
        }
        void finish(RealtimeCommandResult value) { result = value; finishedAt = System.currentTimeMillis(); }
    }
    record Admission(Entry entry, boolean first) {}
    private final Map<String, Entry> entries = new HashMap<>();
    private final int max;
    private final long retention;
    CommandLedger(RealtimeRoutingProperties props) {
        max = props.getMaxTrackedCommands(); retention = Math.multiplyExact(props.getResultRetentionSeconds(), 1000);
    }
    synchronized Admission admit(RealtimeCommand cmd) {
        long now = System.currentTimeMillis();
        entries.entrySet().removeIf(e -> e.getValue().finishedAt > 0 && now - e.getValue().finishedAt > retention);
        Entry e = entries.get(cmd.getCommandId());
        if (e != null) {
            if (!e.digest.equals(RealtimeCommandSignature.bodyDigest(cmd))) {
                throw new IllegalArgumentException("同一commandId对应不同命令内容");
            }
            return new Admission(e, false);
        }
        if (entries.size() >= max) { throw new IllegalStateException("命令跟踪容量已满"); }
        e = new Entry(cmd); entries.put(cmd.getCommandId(), e);
        return new Admission(e, true);
    }
    synchronized RealtimeCommandResult query(RealtimeCommand cmd, String id) {
        Entry e = entries.get(id);
        if (e != null && e.finishedAt > 0 && System.currentTimeMillis() - e.finishedAt > retention) {
            entries.remove(id); e = null;
        }
        if (e == null || !e.tenant.equals(cmd.getTenant()) || !e.session.equals(cmd.getSessionId())) {
            return RealtimeCommandResult.unknown(id, "当前进程无该命令结果");
        }
        return e.result;
    }
}
