package com.qidiangk.smart.voice.realtime.routing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会话目录项（方案 §5.3 L341／L344）：轻量归属租约记录，用于管理命令路由、存活判定与孤儿检测。
 * <p>
 * <b>安全边界</b>：严禁包含模型凭证、PCM 音频或 AGI 运行时对象（L344）——只存可安全跨节点传输的归属元数据。
 * <p>
 * 序列化为 JSON 字符串存入 Redis 会话记录键；其中 {@code owner}／{@code bootId}／{@code sessionId}
 * 三个字段名被续租／删除 Lua 脚本经 {@code cjson.decode} 直接引用来做归属校验，<b>改名即破坏归属校验</b>，
 * 如需重命名必须同步修改脚本。
 *
 * @author mr.g
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionDirectoryEntry implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属节点稳定标识（nodeId，§5.2）。 */
    private String owner;

    /** 归属进程启动标识；owner 重启后改变，旧 token／WS／命令与会话不再绑定到新进程（§5.4 L356）。 */
    private String bootId;

    /** 实时会话唯一标识（{@code RealtimeCallSession.getSessionId()}，UUID）。 */
    private String sessionId;

    /** Asterisk 通道名（如 {@code PJSIP/1001-00000005}）；owner 收到命令后据以查本地 {@code RealtimeSessionRegistry}。 */
    private String channelName;

    /** Asterisk 通道 uniqueId；channel 索引键组成，AGI（{@code AgiChannel}）与 AMI（{@code live.AsteriskChannel}）取值一致。 */
    private String channelUniqueId;

    /** 租户编码（{@code TenantEntity.tenantCode}／{@code TenantContextHolder.getTenantCode()}，均为 String）；命令目标权限复校。 */
    private String tenant;

    /** Asterisk 标识（目录键组成，区分物理交换机）。 */
    private String asteriskId;

    /** 会话绑定 epoch；WS 重连与人工恢复时递增，owner 只认最新（§5.2 L334／L336、§6.3 L402）。登记初值为 0。 */
    private long epoch;

    /** 智能体 ID；管理命令在 owner 业务执行边界复校目标授权（§5.3 L345／L348）。 */
    private String agentId;

    /** 登记时间（epoch millis）；孤儿检测与诊断用（§5.4 L357）。 */
    private long registeredAt;
}
