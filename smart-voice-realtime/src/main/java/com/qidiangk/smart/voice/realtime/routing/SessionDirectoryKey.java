package com.qidiangk.smart.voice.realtime.routing;

import top.jpower.core.util.utils.Fc;

/**
 * 会话目录逻辑键 → 物理 Redis 键构造（方案 §5.3 L341／L343）。
 * <p>
 * 键显式包含 cluster namespace、tenant、Asterisk 标识及 session／channel uniqueId，<b>不用应用名或 endpointId
 * 代替通话标识</b>。两级键：
 * <ul>
 *   <li>会话记录 {@code rt:dir:{ns}:{tenant}:{asteriskId}:s:{sessionId}} → 目录项 JSON（权威归属）</li>
 *   <li>channel 索引 {@code rt:dir:{ns}:{tenant}:{asteriskId}:c:{channelUniqueId}} → owner／bootId／sessionId JSON
 *       （管理命令 endpointId→AMI uniqueId→session 的查找路径）</li>
 * </ul>
 * 每条 Lua 脚本只操作<b>单键</b>（Redis Cluster 同槽安全，§5.3 L343）。组件不得含 {@code :} 以免破坏键结构；
 * 固定协议命名空间不依赖业务前缀；专用字符串模板保证普通操作与 Lua 使用相同的物理键。
 *
 * @author mr.g
 */
public final class SessionDirectoryKey {

    /** 物理键固定前缀。 */
    static final String PREFIX = "rt:dir";
    private static final String SEP = ":";
    private static final String SESSION_SEG = "s";
    private static final String CHANNEL_SEG = "c";

    private final String clusterNamespace;
    private final String tenant;
    private final String asteriskId;

    /**
     * @param clusterNamespace 目录键 cluster 命名空间（多集群共用同一 Redis 时隔离）
     * @param tenant           租户编码（登记端取自 agent、查找端取自鉴权，须同表示以命中同键）
     * @param asteriskId       Asterisk 标识
     */
    public SessionDirectoryKey(String clusterNamespace, String tenant, String asteriskId) {
        this.clusterNamespace = require(clusterNamespace, "clusterNamespace");
        this.tenant = require(tenant, "tenant");
        this.asteriskId = require(asteriskId, "asteriskId");
    }

    /** 由节点身份（提供 clusterNamespace／asteriskId）与租户构造。 */
    public static SessionDirectoryKey of(RealtimeNodeIdentity identity, String tenant) {
        return new SessionDirectoryKey(identity.getClusterNamespace(), tenant, identity.getAsteriskId());
    }

    /** 会话记录物理键（值为 {@link SessionDirectoryEntry} 的 JSON，权威归属）。 */
    public String sessionKey(String sessionId) {
        return base() + SEP + SESSION_SEG + SEP + require(sessionId, "sessionId");
    }

    /** channel 索引物理键（值为 sessionId，管理命令查找路径）。 */
    public String channelKey(String channelUniqueId) {
        return base() + SEP + CHANNEL_SEG + SEP + require(channelUniqueId, "channelUniqueId");
    }

    private String base() {
        return PREFIX + SEP + clusterNamespace + SEP + tenant + SEP + asteriskId;
    }

    /** 信任边界校验：组件非空且不含键分隔符 {@code :}，避免结构被注入破坏。 */
    private static String require(String value, String field) {
        if (Fc.isBlank(value)) {
            throw new IllegalArgumentException("目录键组件不能为空: " + field);
        }
        if (value.indexOf(SEP.charAt(0)) >= 0) {
            throw new IllegalArgumentException("目录键组件不能包含 ':' 分隔符: " + field + "=" + value);
        }
        return value;
    }
}
