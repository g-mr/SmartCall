package com.qidiangk.smart.voice.realtime.integration.livekit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.Serializable;

/**
 * LiveKit 服务端 API 配置（方案 §6.1 L372-375／§7.1 L450）。{@link LiveKitClient} 据此调用 Twirp JSON API 与
 * 签发服务端访问令牌。密钥须与 {@code script/livekit/livekit.yaml} 的 {@code keys} 一致（部署模板见 L7）。
 * <p>
 * {@code url} 是 LiveKit 服务器的 <b>HTTP(S)</b> 基地址（Twirp 走 HTTP，非 {@code ws://}），如 {@code http://127.0.0.1:7880}；
 * 生产经内网或内部 TLS。留空即视为未启用 customize 派发（{@link LiveKitClient} 快速失败）。
 *
 * @author mr.g
 */
@Data
@ConfigurationProperties(prefix = "smart.realtime.customize.livekit")
public class LiveKitProperties implements Serializable {

    /** LiveKit 服务器 HTTP(S) 基地址（Twirp 端点前缀），如 {@code http://127.0.0.1:7880}。 */
    private String url;

    /** LiveKit API Key（对应 livekit.yaml {@code keys} 的键名，如 {@code devkey}）。 */
    private String apiKey;

    /** LiveKit API Secret（对应 livekit.yaml {@code keys} 的密钥值）；HS256 签发访问令牌，禁止入日志。 */
    @lombok.ToString.Exclude
    private String apiSecret;

    /** Agent worker 注册名（CreateDispatch 指定），与 smart-voice-agent {@code AGENT_NAME} 一致，默认 {@code smartcall-agent}。 */
    private String agentName = "smartcall-agent";

    /** 房间空置超时（秒）；§7.1 L450 保留窗口余量，默认 360。 */
    private int roomEmptyTimeoutSeconds = 360;

    /** 房间离开超时（秒）；§7.1 L450，默认 360。 */
    private int roomDepartureTimeoutSeconds = 360;

    /** Twirp HTTP 超时（毫秒，连接＋读取），默认 5000。 */
    private int apiTimeoutMs = 5000;

    /** 服务端 API 访问令牌 TTL（秒）；仅覆盖单次调用往返，短时即可，默认 300。 */
    private long accessTokenTtlSeconds = 300L;

    /**
     * Asterisk 中指向 livekit-sip 的 PJSIP endpoint 名（如 pjsip.conf 的 {@code livekit-trunk}），
     * AGI 线程据此执行 {@code Dial(PJSIP/{roomName}@{sipTrunk},timeout,g)}。AMI 同样用此全名识别内部媒体腿，
     * 不把它当作数据库中的业务线路／坐席。此值不是 LiveKit 服务端的 trunk ID。
     * 留空即视为未启用 customize 派发（{@code AgiRoomDialer} 构造期快速失败）。
     */
    private String sipTrunk;

    /** 桥接 caller 进房间的 {@code Dial} 振铃超时（秒，§6.2 L389 启动总期限对齐），默认 30。 */
    private int dialTimeoutSeconds = 30;
}
