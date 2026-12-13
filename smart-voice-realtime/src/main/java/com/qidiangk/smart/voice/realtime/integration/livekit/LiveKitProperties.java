package com.qidiangk.smart.voice.realtime.integration.livekit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.Serializable;

/**
 * 配置 {@link LiveKitClient} 使用的服务端 API 和访问令牌。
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
}
