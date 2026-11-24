package com.qidiangk.smart.voice.realtime.routing;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 单节点不连接 Redis；多节点复用宿主 jpower-core-redis 的配置。 */
@Data
@ConfigurationProperties("smart.realtime.routing")
public class RealtimeRoutingProperties {
    public enum Transport { LOCAL, REDIS }
    private Transport transport = Transport.LOCAL;
    private String nodeId;
    private String clusterNamespace = "smart";
    /** 同一媒体资源域使用相同标识，不依赖宿主 AMI Bean。 */
    private String asteriskId = "default";
    @lombok.ToString.Exclude
    private String signatureSecret;
    private long directoryTtlSeconds = 60;
    private long refreshIntervalSeconds = 20;
    private long commandExpirySeconds = 30;
    private long commandTimeoutMillis = 3000;
    private long commandAckTimeoutMillis = 1000;
    private long resultRetentionSeconds = 600;
    private int maxTrackedCommands = 10000;
    private int commandWorkers = 8;
    private int commandQueueCapacity = 64;

    public boolean isRedis() { return transport == Transport.REDIS; }

    public void validate() {
        if (transport == null || directoryTtlSeconds <= 0 || refreshIntervalSeconds <= 0
                || refreshIntervalSeconds >= directoryTtlSeconds || commandExpirySeconds <= 0
                || commandTimeoutMillis <= 0 || commandAckTimeoutMillis <= 0
                || commandAckTimeoutMillis > commandTimeoutMillis || resultRetentionSeconds < commandExpirySeconds
                || maxTrackedCommands <= 0 || commandWorkers <= 0 || commandQueueCapacity <= 0) {
            throw new IllegalArgumentException("实时路由配置非法：检查租约、命令超时、结果保留期和并发上限");
        }
        if (isRedis() && (signatureSecret == null || signatureSecret.length() < 32)) {
            throw new IllegalArgumentException("Redis 实时路由须配置各节点共享的 signature-secret（至少32字符）");
        }
    }
}
