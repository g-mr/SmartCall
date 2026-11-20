package com.qidiangk.smart.voice.realtime.routing;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.context.SmartLifecycle;

import top.jpower.core.util.utils.Fc;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Redis 会话归属目录（方案 §5.3）。轻量租约／存活／孤儿／管理命令路由记录，<b>不在实时 WS 中继路径上</b>。
 * <p>
 * <b>键空间一致性</b>：初始化用 {@code SET k v NX PX}（{@code opsForValue().setIfAbsent}）、读取用 {@code GET}，
 * 续租／删除用单键 Lua 比较 owner／bootId／session 后 {@code PEXPIRE}／{@code DEL}（§5.3 L342，绝不 get 后无条件
 * expire/delete）。值统一为 {@link SessionDirectoryEntry} 的 JSON 文本，故用 {@code StringRedisTemplate}
 * 而非计划提到的 Kryo {@code RedisService.getRedisTemplate()}——Lua 需 {@code cjson.decode} 文本值做字段比较。
 * 每条脚本只操作单键（Redis Cluster 同槽安全，§5.3 L343）。
 * <p>
 * 使用复用宿主连接工厂的独立字符串模板，固定协议命名空间，普通操作与 Lua 不受业务前缀影响。
 *
 * @author mr.g
 */
@Slf4j
public class RedisSessionDirectory implements SessionDirectory, SmartLifecycle {

    /**
     * 会话记录守卫脚本：比较 owner／bootId／sessionId 后续租（PEXPIRE）或删除（DEL）。
     * KEYS[1]=会话记录键；ARGV[1]=owner ARGV[2]=bootId ARGV[3]=sessionId ARGV[4]=op(renew|del) ARGV[5]=ttlMs。
     * 返回 1=成功；0=键不存在（幂等）；-1=值损坏（已删除自愈）；-2=归属不符（非本节点所有，拒绝操作）。
     */
    private static final RedisScript<Long> SESSION_GUARD = new DefaultRedisScript<>(
            "local v = redis.call('GET', KEYS[1]) "
                    + "if not v then return 0 end "
                    + "local ok, e = pcall(cjson.decode, v) "
                    + "if not ok or type(e) ~= 'table' then redis.call('DEL', KEYS[1]); return -1 end "
                    + "if e.owner ~= ARGV[1] or e.bootId ~= ARGV[2] or e.sessionId ~= ARGV[3] then return -2 end "
                    + "if ARGV[4] == 'del' then return redis.call('DEL', KEYS[1]) end "
                    + "return redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[5]))",
            Long.class);

    private static final String OP_RENEW = "renew";
    private static final String OP_DEL = "del";
    private static final long GUARD_OK = 1L;

    private final StringRedisTemplate redis;
    private final RealtimeNodeIdentity identity;
    private final RealtimeRoutingProperties props;

    private volatile java.util.concurrent.ScheduledExecutorService renewer;

    /** 仅本进程成功登记的会话；保留归属令牌，晚到的清理不能移除新登记。 */
    private final Map<String, SessionDirectoryEntry> active = new ConcurrentHashMap<>();

    public RedisSessionDirectory(StringRedisTemplate redis, RealtimeNodeIdentity identity, RealtimeRoutingProperties props) {
        this.redis = redis;
        this.identity = identity;
        this.props = props;
        props.validate();

    }

    /**
     * 登记会话目录：分步建立会话记录与 channel 索引（均 {@code SET NX PX}），全部成功才算登记成功；
     * channel 索引失败时对已写入的会话记录做条件清理（§5.3 L343）。
     *
     * @return {@code true} 归属登记成功、可派发；{@code false} 归属冲突或 Redis 不可用（调用方据此拒绝新分布式会话，§5.4 L354）
     */
    public boolean register(SessionDirectoryEntry entry) {
        SessionDirectoryKey key = keyFor(entry.getTenant());
        String sessionKey = key.sessionKey(entry.getSessionId());
        String channelKey = key.channelKey(entry.getChannelUniqueId());
        Duration ttl = Duration.ofSeconds(props.getDirectoryTtlSeconds());
        try {
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(sessionKey, JSONUtil.toJsonStr(entry), ttl))) {
                log.warn("[Routing] 会话目录已存在（归属冲突），拒绝重复登记: sessionKey={}", sessionKey);
                return false;
            }
        } catch (Exception e) {
            log.error("[Routing] 会话目录登记失败（Redis 不可用）: session={} err={}", entry.getSessionId(), e.toString());
            return false;
        }
        try {
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(channelKey, JSONUtil.toJsonStr(Map.of("owner", entry.getOwner(),
                    "bootId", entry.getBootId(), "sessionId", entry.getSessionId())), ttl))) {
                log.warn("[Routing] channel 索引已存在（冲突），条件清理会话记录: channelKey={}", channelKey);
                guardSession(entry, sessionKey, OP_DEL, 0L);
                return false;
            }
        } catch (Exception e) {
            log.error("[Routing] channel 索引登记失败，条件清理会话记录: channelKey={} err={}", channelKey, e.toString());
            guardSession(entry, sessionKey, OP_DEL, 0L);
            return false;
        }
        active.put(sessionKey, entry);
        log.info("[Routing] 目录登记成功: session={} owner={} bootId={} channel={} tenant={}",
                entry.getSessionId(), entry.getOwner(), entry.getBootId(), entry.getChannelUniqueId(), entry.getTenant());
        return true;
    }

    /**
     * 释放会话目录（通话收尾）：Lua 比较归属后删除会话记录与 channel 索引，幂等；尽力而为，失败由 TTL 兜底（§5.4）。
     */
    public void release(SessionDirectoryEntry entry) {
        SessionDirectoryKey key = keyFor(entry.getTenant());
        String sessionKey = key.sessionKey(entry.getSessionId());
        active.remove(sessionKey, entry);
        try {
            long rs = guardSession(entry, sessionKey, OP_DEL, 0L);
            long rc = rs == -2L ? -2L : guardChannel(entry, key.channelKey(entry.getChannelUniqueId()), OP_DEL, 0L);
            log.info("[Routing] 目录释放: session={} sessionRecord={} channelIndex={}", entry.getSessionId(), rs, rc);
        } catch (Exception e) {
            log.warn("[Routing] 目录释放异常（TTL 兜底）: session={} err={}", entry.getSessionId(), e.toString());
        }
    }

    /**
     * 周期续租本节点所有活跃会话的目录租约（默认 20s，§5.3 L342）。
     * 会话记录已失效／非本节点所有时停止续租（本地实时会话不受影响，§5.4 L354）；Redis 短暂异常保留待下轮重试。
     */
    public void renewAll() {
        if (active.isEmpty()) {
            return;
        }
        long ttlMs = props.getDirectoryTtlSeconds() * 1000L;
        for (Map.Entry<String, SessionDirectoryEntry> e : active.entrySet()) {
            String sessionKey = e.getKey();
            SessionDirectoryEntry entry = e.getValue();
            try {
                long rs = guardSession(entry, sessionKey, OP_RENEW, ttlMs);
                if (rs == GUARD_OK) {
                    guardChannel(entry, keyFor(entry.getTenant()).channelKey(entry.getChannelUniqueId()), OP_RENEW, ttlMs);
                } else {
                    log.warn("[Routing] 续租发现会话目录失效（result={}），停止续租: session={}", rs, entry.getSessionId());
                    active.remove(sessionKey);
                }
            } catch (Exception ex) {
                // Redis 短暂不可用：不武断放弃归属，保留待下轮重试（§5.4 L354/L357）
                log.warn("[Routing] 续租异常（下轮重试）: session={} err={}", entry.getSessionId(), ex.toString());
            }
        }
    }

    /** 管理命令查找路径：channelUniqueId → sessionId → 目录项（endpointId 经 AMI 解析出 uniqueId 后调用）。 */
    public Optional<SessionDirectoryEntry> findByChannel(String tenant, String channelUniqueId) {
        if (Fc.isBlank(tenant) || Fc.isBlank(channelUniqueId)) {
            return Optional.empty();
        }
        SessionDirectoryKey key = keyFor(tenant);
        SessionDirectoryEntry index;
        try {
            String json = redis.opsForValue().get(key.channelKey(channelUniqueId));
            if (json == null) { return Optional.empty(); }
            index = JSONUtil.toBean(json, SessionDirectoryEntry.class);
        } catch (Exception e) {
            log.warn("[Routing] 目录查询（channel）异常: channelUniqueId={} err={}", channelUniqueId, e.toString());
            throw new IllegalStateException("无法查询实时通话目录", e);
        }
        if (Fc.isBlank(index.getSessionId())) { return Optional.empty(); }
        return readSession(key, index.getSessionId()).filter(e -> java.util.Objects.equals(e.getOwner(), index.getOwner())
                && java.util.Objects.equals(e.getBootId(), index.getBootId())
                && java.util.Objects.equals(e.getChannelUniqueId(), channelUniqueId));
    }

    /** 直接按 sessionId 读目录项。 */
    public Optional<SessionDirectoryEntry> findBySession(String tenant, String sessionId) {
        if (Fc.isBlank(tenant) || Fc.isBlank(sessionId)) {
            return Optional.empty();
        }
        return readSession(keyFor(tenant), sessionId);
    }

    /** 本节点当前登记的活跃会话数（诊断用）。 */
    public int activeCount() {
        return active.size();
    }

    private Optional<SessionDirectoryEntry> readSession(SessionDirectoryKey key, String sessionId) {
        String json;
        try {
            json = redis.opsForValue().get(key.sessionKey(sessionId));
        } catch (Exception e) {
            log.warn("[Routing] 目录查询（session）异常: session={} err={}", sessionId, e.toString());
            throw new IllegalStateException("无法查询实时会话目录", e);
        }
        if (Fc.isBlank(json)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(JSONUtil.toBean(json, SessionDirectoryEntry.class));
        } catch (Exception e) {
            log.error("[Routing] 目录项反序列化失败: session={} err={}", sessionId, e.toString());
            return Optional.empty();
        }
    }

    private long guardSession(SessionDirectoryEntry entry, String sessionKey, String op, long ttlMs) {
        Long r = redis.execute(SESSION_GUARD, Collections.singletonList(sessionKey),
                entry.getOwner(), entry.getBootId(), entry.getSessionId(), op, String.valueOf(ttlMs));
        return r == null ? 0L : r;
    }

    private long guardChannel(SessionDirectoryEntry entry, String channelKey, String op, long ttlMs) {
        Long r = redis.execute(SESSION_GUARD, Collections.singletonList(channelKey),
                entry.getOwner(), entry.getBootId(), entry.getSessionId(), op, String.valueOf(ttlMs));
        return r == null ? 0L : r;
    }

    private SessionDirectoryKey keyFor(String tenant) {
        return SessionDirectoryKey.of(identity, tenant);
    }
    @Override public synchronized void start() {
        if (isRunning()) { return; }
        renewer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().daemon().name("realtime-directory-renew").factory());
        renewer.scheduleWithFixedDelay(this::renewAll, props.getRefreshIntervalSeconds(),
                props.getRefreshIntervalSeconds(), TimeUnit.SECONDS);
    }
    @Override public synchronized void stop() {
        if (renewer != null) { renewer.shutdownNow(); renewer = null; }
    }
    @Override public boolean isRunning() { return renewer != null && !renewer.isShutdown(); }

}
