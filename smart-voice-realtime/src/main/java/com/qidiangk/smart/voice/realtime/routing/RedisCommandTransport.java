package com.qidiangk.smart.voice.realtime.routing;

import cn.hutool.json.JSONUtil;
import org.redisson.api.RRemoteService;
import org.redisson.api.RedissonClient;
import org.redisson.api.RemoteInvocationOptions;
import org.redisson.config.BaseConfig;
import org.springframework.context.SmartLifecycle;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** 复用 JPower 的 RedissonClient，不创建客户端、网络监听或额外连接配置。 */
@lombok.extern.slf4j.Slf4j
public class RedisCommandTransport implements RealtimeCommandTransport, SmartLifecycle {
    private final RedissonClient redisson;
    private final RealtimeNodeIdentity identity;
    private final RealtimeRoutingProperties props;
    private final Supplier<RealtimeCommandRouter> router;
    private final Map<String, RealtimeCommandEndpoint> clients = new LinkedHashMap<>(16, .75f, true);
    private volatile RRemoteService server;
    private ExecutorService workers;

    public RedisCommandTransport(RedissonClient redisson, RealtimeNodeIdentity identity,
            RealtimeRoutingProperties props, Supplier<RealtimeCommandRouter> router) {
        this.redisson = redisson; this.identity = identity; this.props = props; this.router = router;
    }

    public String serviceName(String owner, String boot) {
        if (owner == null || !owner.matches("[A-Za-z0-9_.-]{1,128}")
                || boot == null || !boot.matches("[A-Za-z0-9_.-]{1,128}")) {
            throw new IllegalArgumentException("目标节点身份非法");
        }
        return "rt:rpc:" + identity.getClusterNamespace() + ":v1:" + owner + ":" + boot;
    }

    @Override public RealtimeCommandResult send(RealtimeCommand command) {
        if (!isRunning()) { return RealtimeCommandResult.unknown(command.getCommandId(), "Redis命令传输尚未就绪"); }
        try {
            String name = serviceName(command.getOwner(), command.getBootId());
            checkNameMapping(name);
            String json = JSONUtil.toJsonStr(command);
            if (json.length() > 65536) { return RealtimeCommandResult.rejected(command.getCommandId(), "命令过大"); }
            String response = client(name).execute(json);
            RealtimeCommandResult result = JSONUtil.toBean(response, RealtimeCommandResult.class);
            if (result == null || result.getStatus() == null) { throw new IllegalStateException("无有效应答"); }
            String expectedId = RealtimeCommand.OP_QUERY.equals(command.getOp())
                    ? command.getArgs().get("commandId") : command.getCommandId();
            if (!expectedId.equals(result.getCommandId()) && !(RealtimeCommand.OP_QUERY.equals(command.getOp())
                    && result.getStatus() == RealtimeCommandResult.Status.REJECTED
                    && command.getCommandId().equals(result.getCommandId()))) {
                throw new IllegalStateException("应答命令ID不符");
            }
            return result;
        } catch (Exception e) {
            log.warn("Redis管理命令未确认: commandId={}, owner={}, cause={}", command.getCommandId(),
                    command.getOwner(), e.getClass().getSimpleName());
            // Redis/ACK/应答超时都不能证明电话动作没有发生，禁止在这里自动生成新命令重试。
            return RealtimeCommandResult.unknown(command.getCommandId(), "未取得owner确认；请按原命令ID查询结果");
        }
    }

    private synchronized RealtimeCommandEndpoint client(String name) {
        RealtimeCommandEndpoint existing = clients.get(name);
        if (existing != null) { return existing; }
        if (clients.size() >= 256) { clients.remove(clients.keySet().iterator().next()); }
            RemoteInvocationOptions options = RemoteInvocationOptions.defaults()
                    .expectAckWithin(props.getCommandAckTimeoutMillis(), TimeUnit.MILLISECONDS)
                    .expectResultWithin(props.getCommandTimeoutMillis(), TimeUnit.MILLISECONDS);
        RealtimeCommandEndpoint endpoint = redisson.getRemoteService(name).get(RealtimeCommandEndpoint.class, options);
        clients.put(name, endpoint);
        return endpoint;
    }

    @Override public synchronized void start() {
        if (isRunning()) { return; }
        String name = serviceName(identity.getNodeId(), identity.getBootId());
        checkNameMapping(name);
        workers = new ThreadPoolExecutor(props.getCommandWorkers(), props.getCommandWorkers(),
                0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(props.getCommandQueueCapacity()),
                Thread.ofVirtual().name("realtime-command-", 0).factory());
        RRemoteService endpoint = redisson.getRemoteService(name);
        try {
            endpoint.register(RealtimeCommandEndpoint.class, json -> {
                if (json == null || json.length() > 65536) {
                    return JSONUtil.toJsonStr(RealtimeCommandResult.rejected(null, "命令为空或过大"));
                }
                try {
                    RealtimeCommand cmd = JSONUtil.toBean(json, RealtimeCommand.class);
                    return JSONUtil.toJsonStr(router.get().executeLocal(cmd));
                } catch (RuntimeException e) {
                    return JSONUtil.toJsonStr(RealtimeCommandResult.rejected(null, "命令格式非法"));
                }
            }, props.getCommandWorkers(), workers);
            server = endpoint;
        } catch (RuntimeException e) { workers.shutdownNow(); throw e; }
    }

    @Override public synchronized void stop() {
        RRemoteService endpoint = server;
        server = null;
        try { if (endpoint != null) { endpoint.deregister(RealtimeCommandEndpoint.class); } }
        finally {
            if (workers != null) { workers.shutdownNow(); }
            clients.clear();
        }
    }
    @Override public boolean isRunning() { return server != null; }

    /** 避免请求线程的租户前缀改变集群协议地址；不修改宿主全局 NameMapper。 */
    private void checkNameMapping(String name) {
        var config = redisson.getConfig();
        for (String fieldName : new String[]{"singleServerConfig", "clusterServersConfig", "sentinelServersConfig",
                "replicatedServersConfig", "masterSlaveServersConfig"}) {
            Field field = ReflectionUtils.findField(config.getClass(), fieldName);
            if (field == null) { continue; }
            ReflectionUtils.makeAccessible(field);
            Object value = ReflectionUtils.getField(field, config);
            if (!(value instanceof BaseConfig<?> base)) { continue; }
            var mapper = base.getNameMapper();
            for (String key : new String[]{name, "{" + name + ":" + RealtimeCommandEndpoint.class.getName() + "}:tasks",
                    "{" + name + ":remote}:probe:ack", "{remote_response}:probe"}) {
                if (!key.equals(mapper.map(key))) {
                    throw new IllegalStateException("实时RPC命名空间不能叠加动态前缀；请配置jpower.redis.prefix.ignore: "
                            + "rt:*, {rt:*, {remote_response}:*");
                }
            }
        }
    }
}
