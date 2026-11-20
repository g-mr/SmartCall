package com.qidiangk.smart.voice.realtime.routing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/** 版本化管理命令：本地直调或通过 Redis RPC 定向交给 owner，不携带内部 URL。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeCommand implements Serializable {

    @Builder.Default
    private int version = 1;
    @Builder.Default
    private String cluster = "smart";

    @Serial
    private static final long serialVersionUID = 1L;

    /** 操作类型：挂机。 */
    public static final String OP_HANGUP = "HANGUP";
    /** 操作类型：管理端强制转人工直呼（resumeAfter 由发起路径决定，见 §7.2 L471）。 */
    public static final String OP_TRANSFER = "TRANSFER";
    public static final String OP_QUERY = "QUERY";

    /** 命令唯一 ID（幂等去重 + 超时后同 ID 查询结果，§5.3 L346）。 */
    private String commandId;
    /** 操作类型（{@link #OP_HANGUP}／{@link #OP_TRANSFER}）。 */
    private String op;

    /** 目标租户（owner 侧复校）。 */
    private String tenant;
    /** 目标会话 ID（owner 侧复校当前状态）。 */
    private String sessionId;
    /** 目标 Asterisk 通道 uniqueId。 */
    private String channelUniqueId;
    /** 目标通道名；owner 据此查本地 {@code RealtimeSessionRegistry}。 */
    private String channelName;
    /** 目标 owner nodeId（owner 侧复校）。 */
    private String owner;
    /** 目标 owner bootId；owner 重启后变更，旧命令据此判失效（§5.4 L356）。 */
    private String bootId;

    /** 操作参数（如 TRANSFER 的 dialString／resumeAfter）；不含凭证。 */
    private Map<String, String> args;

    /** 命令短时有效期（epoch millis）；过期即拒，防重放（§5.3 L346）。 */
    private long expiry;
    /** HMAC-SHA256 服务签名，覆盖 commandId／op／请求体摘要／expiry（§5.3 L346）。 */
    private String signature;
}
