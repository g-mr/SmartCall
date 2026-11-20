package com.qidiangk.smart.voice.realtime.routing;

import cn.hutool.json.JSONUtil;
import com.qidiangk.smart.voice.realtime.RealtimeCallSession;
import com.qidiangk.smart.voice.realtime.RealtimeSessionRegistry;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;
import lombok.extern.slf4j.Slf4j;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** 框架通话控制入口：调用方不区分本地／远端，不接收节点 URL。 */
@Slf4j
public class RealtimeCommandRouter {
    private final RealtimeNodeIdentity identity;
    private final RealtimeRoutingProperties props;
    private final SessionDirectory directory;
    private final RealtimeSessionRegistry registry;
    private final RealtimeCommandTransport transport;
    private final CommandLedger ledger;

    public RealtimeCommandRouter(RealtimeNodeIdentity identity, RealtimeRoutingProperties props,
            SessionDirectory directory, RealtimeSessionRegistry registry, RealtimeCommandTransport transport) {
        this.identity = identity; this.props = props; this.directory = directory;
        this.registry = registry; this.transport = transport; ledger = new CommandLedger(props);
    }

    /** empty 表示没有对应实时会话，宿主可继续普通电话业务。失败结果不可退回直接控制电话。 */
    public Optional<RealtimeCommandResult> dispatchByChannel(String tenant, String channelId, String channelName,
            String op, Map<String, String> args) {
        return prepareByChannel(tenant, channelId, channelName, op, args).map(this::dispatch);
    }

    /** 需要重试／查询时保存此信封；宿主无需解析 owner 或维护目录。 */
    public Optional<RealtimeCommand> prepareByChannel(String tenant, String channelId, String channelName,
            String op, Map<String, String> args) {
        if (blank(tenant) || blank(channelId)) { return Optional.empty(); }
        Optional<SessionDirectoryEntry> target = directory.findByChannel(tenant, channelId);
        if (target.isEmpty()) {
            RealtimeCallSession local = registry.get(channelName);
            if (local != null && Objects.equals(tenant, local.getTenant())
                    && Objects.equals(channelId, local.getChannelUniqueId())) {
                target = Optional.of(SessionDirectoryEntry.builder().tenant(tenant)
                        .channelUniqueId(channelId).channelName(channelName).sessionId(local.getSessionId())
                        .owner(identity.getNodeId()).bootId(identity.getBootId()).build());
            }
        }
        return target.map(entry -> createCommand(entry, op, args));
    }

    public RealtimeCommandResult dispatch(SessionDirectoryEntry target, String op, Map<String, String> args) {
        if (target == null) { return RealtimeCommandResult.rejected(null, "目标会话归属未解析"); }
        return dispatch(createCommand(target, op, args));
    }

    /** 保留此信封可按原 commandId／有效期重试，避免调用超时后重新生成转接命令。 */
    public RealtimeCommand createCommand(SessionDirectoryEntry target, String op, Map<String, String> args) {
        RealtimeCommand cmd = RealtimeCommand.builder().version(1).cluster(identity.getClusterNamespace())
                .commandId(UUID.randomUUID().toString()).op(op).tenant(target.getTenant())
                .sessionId(target.getSessionId()).channelUniqueId(target.getChannelUniqueId())
                .channelName(target.getChannelName()).owner(target.getOwner()).bootId(target.getBootId())
                .args(args == null ? Map.of() : Map.copyOf(args))
                .expiry(System.currentTimeMillis() + props.getCommandExpirySeconds() * 1000).build();
        RealtimeCommandSignature.sign(identity.getSignatureSecret(), cmd);
        return cmd;
    }

    public RealtimeCommandResult dispatch(RealtimeCommand command) {
        if (command == null) { return RealtimeCommandResult.rejected(null, "命令为空"); }
        RealtimeCommand cmd = snapshot(command);
        return identity.isSelf(cmd.getOwner(), cmd.getBootId()) ? executeLocal(cmd) : transport.send(cmd);
    }

    public RealtimeCommandResult query(SessionDirectoryEntry target, String commandId) {
        return dispatch(target, RealtimeCommand.OP_QUERY, Map.of("commandId", commandId));
    }

    public RealtimeCommandResult query(RealtimeCommand original) {
        if (original == null) { return RealtimeCommandResult.rejected(null, "缺少原命令"); }
        SessionDirectoryEntry target = SessionDirectoryEntry.builder().owner(original.getOwner()).bootId(original.getBootId())
                .tenant(original.getTenant()).sessionId(original.getSessionId()).channelName(original.getChannelName())
                .channelUniqueId(original.getChannelUniqueId()).build();
        return query(target, original.getCommandId());
    }

    /** 本地调用与 Redis RPC 经过相同签名、身份、会话和幂等校验。 */
    public RealtimeCommandResult executeLocal(RealtimeCommand command) {
        if (command == null) { return RealtimeCommandResult.rejected(null, "命令为空"); }
        String id = command.getCommandId();
        final RealtimeCommand cmd;
        try {
            cmd = snapshot(command);
            if (cmd.getVersion() != 1 || !identity.getClusterNamespace().equals(cmd.getCluster())
                    || blank(id) || blank(cmd.getTenant()) || blank(cmd.getSessionId())
                    || blank(cmd.getChannelUniqueId()) || blank(cmd.getChannelName()) || blank(cmd.getOp())
                    || !identity.isSelf(cmd.getOwner(), cmd.getBootId())) {
                return RealtimeCommandResult.rejected(id, "协议、集群或目标身份不符");
            }
            if (!RealtimeCommandSignature.verify(identity.getSignatureSecret(), cmd)) {
                return RealtimeCommandResult.rejected(id, "命令签名无效或命令已过期");
            }
            if (cmd.getExpiry() > System.currentTimeMillis() + props.getCommandExpirySeconds() * 1000 + 5000) {
                return RealtimeCommandResult.rejected(id, "命令有效期超过允许范围");
            }
        } catch (RuntimeException e) { return RealtimeCommandResult.rejected(id, "命令格式非法"); }
        if (RealtimeCommand.OP_QUERY.equals(cmd.getOp())) {
            String queried = cmd.getArgs() == null ? null : cmd.getArgs().get("commandId");
            return blank(queried) ? RealtimeCommandResult.rejected(id, "缺少待查询命令ID") : copy(ledger.query(cmd, queried));
        }
        final CommandLedger.Admission admission;
        try { admission = ledger.admit(cmd); }
        catch (RuntimeException e) { return RealtimeCommandResult.rejected(id, e.getMessage()); }
        CommandLedger.Entry entry = admission.entry();
        if (!admission.first()) { return copy(entry.result); }
        try {
            Optional<SessionDirectoryEntry> current = directory.findBySession(cmd.getTenant(), cmd.getSessionId());
            if (current.isPresent() && (!identity.isSelf(current.get().getOwner(), current.get().getBootId())
                    || !Objects.equals(current.get().getChannelUniqueId(), cmd.getChannelUniqueId()))) {
                entry.finish(RealtimeCommandResult.rejected(id, "当前归属不符"));
            } else {
                RealtimeCallSession session = registry.get(cmd.getChannelName());
                if (session == null || !Objects.equals(session.getSessionId(), cmd.getSessionId())
                        || !Objects.equals(session.getTenant(), cmd.getTenant())
                        || !Objects.equals(session.getChannelUniqueId(), cmd.getChannelUniqueId())) {
                    entry.finish(RealtimeCommandResult.rejected(id, "本地会话或租户、通道身份不符"));
                } else if (RealtimeCommand.OP_HANGUP.equals(cmd.getOp())) {
                    session.requestManagedHangup().whenComplete((ignored, failure) -> entry.finish(failure == null
                            ? RealtimeCommandResult.completed(id) : RealtimeCommandResult.failed(id, "挂机执行失败")));
                } else if (RealtimeCommand.OP_TRANSFER.equals(cmd.getOp())) {
                    var args = cmd.getArgs() == null ? Map.<String, String>of() : cmd.getArgs();
                    String dial = args.get("dialString"), queue = args.get("queueName");
                    String resume = args.getOrDefault("resumeAfter", "false");
                    String target = blank(dial) ? queue : dial;
                    int ring;
                    try { ring = Integer.parseInt(args.getOrDefault("ringTime", "0")); }
                    catch (NumberFormatException invalid) { ring = -1; }
                    if (blank(dial) == blank(queue) || target.length() > 2048
                            || target.chars().anyMatch(Character::isISOControl) || ring < 0
                            || !(resume.equals("true") || resume.equals("false"))) {
                        entry.finish(RealtimeCommandResult.rejected(id, "转接参数非法"));
                    } else {
                        var request = new TransferRequest(queue, ring, dial, Boolean.parseBoolean(resume));
                        // 历史直呼路径保留原方法，标准队列进入同一控制状态机。
                        var result = blank(queue) && !args.containsKey("ringTime")
                                ? session.requestManagedTransfer(dial, Boolean.parseBoolean(resume))
                                : session.requestManagedTransfer(request);
                        result.whenComplete((outcome, failure) -> entry.finish(
                                failure == null && outcome != null && outcome.answered()
                                        ? RealtimeCommandResult.completed(id) : RealtimeCommandResult.failed(id, "转接未完成或未接听")));
                    }
                } else { entry.finish(RealtimeCommandResult.rejected(id, "未知管理操作")); }
            }
        } catch (RuntimeException e) {
            log.warn("实时管理命令执行失败: commandId={}", id, e);
            entry.finish(RealtimeCommandResult.failed(id, "电话控制执行失败"));
        }
        return copy(entry.result);
    }

    private static RealtimeCommand snapshot(RealtimeCommand cmd) {
        String json = JSONUtil.toJsonStr(cmd);
        if (json.length() > 65536) { throw new IllegalArgumentException("命令过大"); }
        return JSONUtil.toBean(json, RealtimeCommand.class);
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static RealtimeCommandResult copy(RealtimeCommandResult result) {
        return RealtimeCommandResult.builder().commandId(result.getCommandId()).status(result.getStatus())
                .message(result.getMessage()).build();
    }
}
