package com.qidiangk.smart.voice.realtime.integration.asterisk;

import com.qidiangk.smart.voice.realtime.api.*;
import com.qidiangk.smart.voice.realtime.config.RealtimeTelephoneProperties;
import com.qidiangk.smart.voice.realtime.model.RealtimeSessionConfig;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.OriginateAction;
import org.springframework.beans.factory.ObjectProvider;
import java.net.URI;
import java.util.Map;

/** 仅提供一次标准 AMI 外呼，接通后进入同一个 DTO 会话入口。 */
public final class RealtimeOutboundCalls {
    private final ObjectProvider<ManagerConnection> managers;
    private final PendingConversations pending;
    private final RealtimeTelephoneProperties properties;
    public RealtimeOutboundCalls(ObjectProvider<ManagerConnection> managers, PendingConversations pending,
                                 RealtimeTelephoneProperties properties) {
        this.managers = managers; this.pending = pending; this.properties = properties;
    }
    public OutboundCallReference dial(DialRequest request, RealtimeSessionConfig config) {
        String callback = properties.getAdvertisedAgiUrl();
        if (callback == null) {
            throw new IllegalStateException("基础外呼须配置 smart.realtime.telephone.advertised-agi-url");
        }
        URI uri = URI.create(callback);
        if (!"agi".equals(uri.getScheme()) || uri.getHost() == null || !"/realtime.agi".equals(uri.getPath())
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("外呼回调须为实例专属 agi://host:port/realtime.agi 地址");
        }
        ManagerConnection manager = managers.getIfAvailable();
        if (manager == null) {
            throw new IllegalStateException("基础外呼需要 AMI 连接配置");
        }
        String id = pending.put(config, request.timeoutSeconds());
        var action = new OriginateAction();
        action.setChannel(request.channel()); action.setChannelId(id); action.setActionId(id);
        action.setApplication("AGI");
        action.setData(callback);
        action.setAsync(true);
        action.setTimeout(request.timeoutSeconds() * 1000L);
        action.setCallerId(request.callerId());
        action.setVariables(Map.of(PendingConversations.VARIABLE, id));
        final org.asteriskjava.manager.response.ManagerResponse response;
        try {
            response = manager.sendAction(action, 3000L);
        }
        catch (Exception uncertain) {
            // 网络超时可能发生在 PBX 已接受以后，保留快照并诚实返回未知；不自动重拨。
            return new OutboundCallReference(id, OutboundCallReference.Submission.UNKNOWN);
        }
        if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
            pending.remove(id);
            throw new IllegalStateException("AMI 拒绝外呼请求");
        }
        return new OutboundCallReference(id, OutboundCallReference.Submission.ACCEPTED);
    }
}
