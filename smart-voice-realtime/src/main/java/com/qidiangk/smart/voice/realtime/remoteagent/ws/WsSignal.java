package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * holder↔owner 内部信令（{@code ws.*} 保留命名空间）。这些帧<b>不是</b> Python 面向的控制消息
 * （{@code control_protocol.py} 的类型为 {@code session./turn./response./cmd./user./bot./function./context./audio./command.}，
 * <b>不含 {@code ws.}</b>），仅在 Java holder 与 owner 之间经中继传递，<b>绝不转发给 Python</b>。
 * <ul>
 *   <li>{@code ws.bound}（holder→owner）：Python WS 落点验签后上报，携令牌内 bootId、holder 节点／连接标识、proposedEpoch、
 *       是否首连；owner 据此裁决 epoch（§6.2 L382／§6.3 L401）。</li>
 *   <li>{@code ws.bind}（owner→holder）：epoch 裁决结果，按 connId 精确寻址；被接受者采纳新 epoch，其余 holder 自知被取代而关闭。</li>
 *   <li>{@code ws.close}（双向）：连接终结通知（Python 关闭上报 owner；owner 收尾下发 holder 关连接并解绑）。
 *       <b>holder→owner 方向须携 holderNode／connId</b>（{@link #closed}）：owner 据此作废<b>已被取代</b> holder 的
 *       延迟关闭事件（§6.3 L402），否则会在新连接健康时误武装重连看门狗。</li>
 * </ul>
 * 两端均为受信 Java，故用 {@code NON_NULL} 紧凑序列化，无 {@code extra=forbid} 约束。
 *
 * @author mr.g
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WsSignal {

    public static final String TYPE_BOUND = "ws.bound";
    public static final String TYPE_BIND = "ws.bind";
    public static final String TYPE_CLOSE = "ws.close";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_REJECTED = "rejected";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private String type;
    private String sessionId;
    /** ws.bound：令牌内 proposedEpoch；ws.bind：owner 裁定的权威 epoch。 */
    private long epoch;
    /** ws.bound：令牌内 owner bootId（供 owner 校验令牌是否本进程签发，§5.4）。 */
    private String bootId;
    /** ws.bound：holder 节点标识；ws.close（holder→owner）：上报关闭的 holder 节点，与 connId 成对定位连接。 */
    private String holderNode;
    /** ws.bound／ws.bind：holder 连接标识（精确寻址，避免多 holder 误采纳）；ws.close：关闭的连接标识。 */
    private String connId;
    /** ws.bound：true=bootstrap 首连，false=reconnect 重连。 */
    private Boolean fresh;
    /** ws.bind：accepted／rejected。 */
    private String status;
    /** ws.bind 拒绝原因／ws.close 原因（脱敏）。 */
    private String reason;

    public static WsSignal bound(String sessionId, String bootId, String holderNode, String connId,
                                 long proposedEpoch, boolean fresh) {
        return new WsSignal().setType(TYPE_BOUND).setSessionId(sessionId).setBootId(bootId)
                .setHolderNode(holderNode).setConnId(connId).setEpoch(proposedEpoch).setFresh(fresh);
    }

    public static WsSignal bind(String sessionId, String connId, long epoch, String status, String reason) {
        return new WsSignal().setType(TYPE_BIND).setSessionId(sessionId).setConnId(connId)
                .setEpoch(epoch).setStatus(status).setReason(reason);
    }

    /** owner→holder：令 holder 关闭本会话的 Python 连接（按 sessionId 匹配，无需连接标识）。 */
    public static WsSignal close(String sessionId, String reason) {
        return new WsSignal().setType(TYPE_CLOSE).setSessionId(sessionId).setReason(reason);
    }

    /**
     * holder→owner：上报本节点一条 Python 连接已终结。<b>必须携 holderNode／connId</b>——connId 取自容器
     * {@code WebSocketSession#getId()}，仅<b>节点内</b>唯一，故 owner 须与 holderNode 成对比较才能判定这条关闭
     * 是否来自当前有效连接（§6.3 L402「旧 socket 与旧 holder 的延迟事件全部失效」）。
     */
    public static WsSignal closed(String sessionId, String holderNode, String connId, String reason) {
        return new WsSignal().setType(TYPE_CLOSE).setSessionId(sessionId)
                .setHolderNode(holderNode).setConnId(connId).setReason(reason);
    }

    public String encode() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (Exception e) {
            throw new IllegalStateException("ws 信令序列化失败", e);
        }
    }

    /** 廉价提取 {@code type} 字段（非对象／无 type 返回 {@code null}），供 binder 分流信令与控制帧。 */
    public static String typeOf(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(json).path("type").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    /** 是否内部信令类型（{@code ws.} 前缀）；Python 不得发送此类帧（holder 上行侧拒绝，见 binder）。 */
    public static boolean isSignalType(String type) {
        return type != null && type.startsWith("ws.");
    }

    public static WsSignal parse(String json) {
        try {
            return MAPPER.readValue(json, WsSignal.class);
        } catch (Exception e) {
            return null;
        }
    }
}
