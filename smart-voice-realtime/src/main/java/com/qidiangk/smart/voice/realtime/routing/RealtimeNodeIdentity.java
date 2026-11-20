package com.qidiangk.smart.voice.realtime.routing;

import lombok.Getter;
import java.net.InetAddress;
import java.util.UUID;

/** 节点与启动身份；不读取宿主业务配置，不保存内部 HTTP 地址。 */
@Getter
public class RealtimeNodeIdentity {
    private final String nodeId;
    private final String bootId = UUID.randomUUID().toString();
    private final String clusterNamespace;
    private final String asteriskId;
    private final String signatureSecret;

    public RealtimeNodeIdentity(RealtimeRoutingProperties props) {
        props.validate();
        nodeId = component(props.getNodeId() == null || props.getNodeId().isBlank()
                ? host() + "-" + ProcessHandle.current().pid() : props.getNodeId(), "node-id");
        clusterNamespace = component(props.getClusterNamespace(), "cluster-namespace");
        asteriskId = component(props.getAsteriskId(), "asterisk-id");
        signatureSecret = props.getSignatureSecret() == null || props.getSignatureSecret().isBlank()
                ? UUID.randomUUID() + "-" + UUID.randomUUID() : props.getSignatureSecret();
    }

    public boolean isSelf(String owner, String boot) { return nodeId.equals(owner) && bootId.equals(boot); }

    private static String component(String s, String field) {
        if (s == null || !s.trim().matches("[A-Za-z0-9_.-]{1,128}")) {
            throw new IllegalArgumentException(field + " 仅允许1至128位字母、数字、下划线、点和短横线");
        }
        return s.trim();
    }

    private static String host() {
        try { return InetAddress.getLocalHost().getHostName().replaceAll("[^A-Za-z0-9_.-]", "_"); }
        catch (Exception e) { return "node-" + UUID.randomUUID(); }
    }
}
