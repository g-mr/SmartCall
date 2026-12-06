package com.qidiangk.smart.voice.realtime.api;

import com.qidiangk.smart.voice.realtime.RealtimeCallSession;
import com.qidiangk.smart.voice.realtime.RealtimeSessionRunner;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AsteriskCallConnection;
import com.qidiangk.smart.voice.realtime.integration.asterisk.RealtimeOutboundCalls;
import com.qidiangk.smart.voice.realtime.media.RealtimeMedia;
import com.qidiangk.smart.voice.realtime.media.RealtimeMediaPipeline;
import com.qidiangk.smart.voice.realtime.model.*;
import com.qidiangk.smart.voice.realtime.remoteagent.*;
import com.qidiangk.smart.voice.realtime.routing.*;
import com.qidiangk.smart.voice.realtime.transfer.TransferRequest;
import java.util.Map;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.SetVarAction;
import org.springframework.beans.factory.ObjectProvider;
import com.qidiangk.smart.voice.asterisk.agi.fastagi.support.AgiHangupController;
import java.util.ArrayList;
import java.util.Objects;
import java.nio.file.Path;

/** 统一同步通话入口。默认电话接入在 AGI 所有者线程调用，调用方无需装配内部资源。 */
public class RealtimeConversations {
    private final RealtimeModelAdapterFactory adapters;
    private final RealtimeSessionRunner runner;
    private final ObjectProvider<ManagerConnection> managers;
    private final ObjectProvider<RemoteAgentRuntime> remote;
    private final ObjectProvider<SessionDirectory> directories;
    private final ObjectProvider<RealtimeCommandRouter> routers;
    private final ObjectProvider<RealtimeCallExtensions> defaults;
    private final ObjectProvider<RealtimeOutboundCalls> outbound;
    private final Path speakerModels;

    public RealtimeConversations(RealtimeModelAdapterFactory adapters, RealtimeSessionRunner runner,
            ObjectProvider<ManagerConnection> managers, ObjectProvider<RemoteAgentRuntime> remote,
            ObjectProvider<SessionDirectory> directories, ObjectProvider<RealtimeCommandRouter> routers,
            ObjectProvider<RealtimeCallExtensions> defaults, ObjectProvider<RealtimeOutboundCalls> outbound) {
        this(adapters, runner, managers, remote, directories, routers, defaults, outbound, Path.of("/models"));
    }

    public RealtimeConversations(RealtimeModelAdapterFactory adapters, RealtimeSessionRunner runner,
            ObjectProvider<ManagerConnection> managers, ObjectProvider<RemoteAgentRuntime> remote,
            ObjectProvider<SessionDirectory> directories, ObjectProvider<RealtimeCommandRouter> routers,
            ObjectProvider<RealtimeCallExtensions> defaults, ObjectProvider<RealtimeOutboundCalls> outbound,
            Path speakerModels) {
        this.adapters = adapters; this.runner = runner; this.managers = managers; this.remote = remote;
        this.directories = directories; this.routers = routers;
        this.defaults = defaults;
        this.outbound = outbound;
        this.speakerModels = speakerModels;
    }

    public OutboundCallReference dial(DialRequest request, RealtimeSessionConfig source) {
        Objects.requireNonNull(request, "缺少外呼请求");
        var config = RealtimeSessionConfigurations.snapshot(source);
        if (config.effectiveExecutionMode() == ExecutionMode.PYTHON_AGENT && remote.getIfAvailable() == null) {
            throw new IllegalStateException("Python Agent 未启用");
        }
        adapters.resolve(config);
        var calls = outbound.getIfAvailable();
        if (calls == null) { throw new IllegalStateException("未装配电话接入"); }
        return calls.dial(request, config);
    }

    /** 外呼接通进入对话后，可用返回的 callId 控制，仍由目录负责实例路由。 */
    public RealtimeCommandResult hangupByCallId(String tenant, String callId) {
        var directory = directories.getIfAvailable();
        var router = routers.getIfAvailable();
        if (directory == null || router == null) { throw new IllegalStateException("未装配实时通话控制"); }
        return directory.findByChannel(tenant, callId).map(target -> router.dispatch(target, RealtimeCommand.OP_HANGUP, Map.of()))
                .orElseGet(() -> RealtimeCommandResult.rejected(null, "电话尚未进入实时对话或已经结束"));
    }

    /** 同实例/跨实例使用相同入口；外层业务接口负责租户授权。 */
    public RealtimeCommandResult hangup(String tenant, String sessionId) {
        return command(tenant, sessionId, RealtimeCommand.OP_HANGUP, Map.of());
    }

    public RealtimeCommandResult transfer(String tenant, String sessionId, TransferRequest request) {
        Objects.requireNonNull(request, "缺少转接请求");
        var args = new java.util.HashMap<String, String>();
        if (request.isDirectDial()) { args.put("dialString", request.dialString()); }
        else { args.put("queueName", request.queueName()); }
        args.put("ringTime", String.valueOf(request.ringTime()));
        args.put("resumeAfter", String.valueOf(request.resumeAfter()));
        return command(tenant, sessionId, RealtimeCommand.OP_TRANSFER, args);
    }

    private RealtimeCommandResult command(String tenant, String sessionId, String op, Map<String, String> args) {
        var directory = directories.getIfAvailable();
        var router = routers.getIfAvailable();
        if (directory == null || router == null) { throw new IllegalStateException("未装配实时通话控制"); }
        return directory.findBySession(tenant, sessionId).map(target -> router.dispatch(target, op, args))
                .orElseGet(() -> RealtimeCommandResult.rejected(null, "未找到实时通话"));
    }

    public void converse(CallConnection call, RealtimeSessionConfig config) {
        converse(call, config, defaults.getIfAvailable(() -> RealtimeCallExtensions.NONE));
    }

    public void converse(CallConnection call, RealtimeSessionConfig source, RealtimeCallExtensions extensions) {
        Objects.requireNonNull(call, "缺少电话句柄");
        Objects.requireNonNull(source, "缺少会话配置 DTO");
        Objects.requireNonNull(extensions, "缺少业务扩展");
        if (!(call instanceof AsteriskCallConnection connection)) {
            throw new IllegalArgumentException("当前电话接入支持 AsteriskCallConnection");
        }
        var support = connection.support();
        if (Thread.currentThread() != support.thread()) {
            throw new IllegalStateException("电话对话必须在 AGI 所有者线程启动");
        }
        var config = RealtimeSessionConfigurations.snapshot(source);
        var mode = config.effectiveExecutionMode();
        // 工具 schema 的生成属于框架机制，不要求业务 Registry 重复装配。
        if (!extensions.functionHandlers().isEmpty()) {
            var tools = new ArrayList<>(config.getTools());
            for (var handler : extensions.functionHandlers()) {
                var definition = handler.toolDefinition();
                if (definition != null && tools.stream().noneMatch(t -> Objects.equals(t.get("name"), definition.get("name")))) {
                    tools.add(definition);
                }
            }
            config.setTools(tools);
        }
        config = RealtimeSessionConfigurations.snapshot(config);
        RemoteAgentRuntime runtime = mode == ExecutionMode.PYTHON_AGENT ? remote.getIfAvailable() : null;
        if (mode == ExecutionMode.PYTHON_AGENT && runtime == null) {
            throw new IllegalStateException("Python Agent 未启用，请配置 smart.realtime.customize.livekit.url");
        }
        var adapter = adapters.resolve(config);
        CustomizeRoomDialer context = runtime == null ? null : Objects.requireNonNull(runtime.create(support), "远端上下文不能为空");
        RealtimeMedia media = context == null
                ? new RealtimeMediaPipeline(adapter.getOutputSampleRate(config), adapter.playbackSettings(config))
                : new CustomizeRemoteMedia(context);
        ManagerConnection manager = managers.getIfAvailable();
        RealtimeCallSession session = null;
        try {
            session = new RealtimeCallSession(adapter, config, support, media,
                    extensions.interceptors(), extensions.functionHandlers(), config.getVariables(),
                    new AgiHangupController(support, manager), extensions.recorder(), speakerModels);
            if (context != null) { runtime.register(session.getSessionId(), context); }
            markChannel(manager, call.channelName(), session.getSessionId());
            runner.run(support, session, media, config);
        } finally {
            try { if (session != null) { session.shutdown(); } }
            finally {
                try { media.close(); }
                finally { if (runtime != null && session != null) { runtime.unregister(session.getSessionId(), context); } }
            }
        }
    }

    private void markChannel(ManagerConnection manager, String channel, String id) {
        if (manager == null || channel == null) { return; }
        try { manager.sendAction(new SetVarAction(channel, RealtimeCallSession.REALTIME_CHANNEL_VAR, id), 2000L); }
        catch (Exception ignored) { /* 目录是归属权威，通道标记失败不阻断通话。 */ }
    }
}
