package com.qidiangk.smart.voice.realtime.relay;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * WS holder↔owner 中继信封（方案 §5.2 L334／L335）。承载单条<b>不透明</b> WS 控制帧，经 Redis Pub/Sub 每会话频道转发。
 * 中继层不解释 {@link #payload}（其为 §6.3 WS v1 协议 JSON，由 owner／holder 业务端解析）；方向由频道名隐含
 * （{@code rt:{sessionId}:up}／{@code rt:{sessionId}:dn}），不入信封。
 * <ul>
 *   <li>{@link #epoch}：holder 连接代次；owner 只认最新 epoch（§5.2 L336，重连递增）。裁决权威在 owner，中继仅携带不裁决。</li>
 *   <li>{@link #seq}：每会话每方向单调递增序号，供接收侧水位／缺口检测触发 resync（§5.2 L335）。</li>
 * </ul>
 *
 * @author mr.g
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeRelayMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 逻辑会话 ID（频道名组成部分）。 */
    private String sessionId;
    /** holder 连接代次；owner 只认最新 epoch，重连递增（§5.2 L336）。 */
    private long epoch;
    /** 每会话每方向单调序号，供接收侧水位／缺口检测（§5.2 L335）。 */
    private long seq;
    /** 不透明 WS 控制帧 JSON（§6.3）；中继不解释，仅转发。 */
    private String payload;
}
