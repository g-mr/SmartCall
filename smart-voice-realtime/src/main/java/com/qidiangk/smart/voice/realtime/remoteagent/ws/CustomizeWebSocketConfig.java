package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import com.qidiangk.smart.voice.realtime.config.RemoteAgentWsProperties;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/**
 * 注册 Agent 控制 WebSocket，并将容器缓冲上限与协议帧大小对齐。
 * 连接通过 {@code Authorization} 携带令牌，由绑定器校验。
 *
 * @author mr.g
 */
@EnableWebSocket
public class CustomizeWebSocketConfig implements WebSocketConfigurer {

	/** 控制 WS 单一路径：Nginx round-robin 到任一实例即 holder，不做 nodeId 精确映射。 */
	public static final String WS_PATH = "/ws/realtime";
	/** 文本帧缓冲上限＝协议控制帧上限（{@code control_protocol.MAX_CONTROL_BYTES}）。 */
	private static final int MAX_TEXT_BUFFER_BYTES = 1024 * 1024;
	/** 二进制帧缓冲上限：容纳单帧 PCM（16KiB）＋16B 头，留余量取 64KiB。 */
	private static final int MAX_BINARY_BUFFER_BYTES = 64 * 1024;

	private final CustomizeControlWebSocketHandler handler;
	private final RemoteAgentWsProperties properties;

	public CustomizeWebSocketConfig(CustomizeControlWebSocketHandler handler, RemoteAgentWsProperties properties) {
		this.handler = handler;
		this.properties = properties;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, properties.getPath()).setAllowedOriginPatterns("*");
	}

	/** 调 JSR-356 容器缓冲上限以对齐协议帧上限（大 hello 快照帧不被 1009 关闭）。 */
	@Bean
	@ConditionalOnMissingBean(ServletServerContainerFactoryBean.class)
	public ServletServerContainerFactoryBean createWebSocketContainer() {
		ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
		container.setMaxTextMessageBufferSize(MAX_TEXT_BUFFER_BYTES);
		container.setMaxBinaryMessageBufferSize(MAX_BINARY_BUFFER_BYTES);
		return container;
	}
}
