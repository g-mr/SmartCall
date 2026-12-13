package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import lombok.extern.slf4j.Slf4j;
import com.qidiangk.smart.voice.realtime.remoteagent.protocol.ControlCodec;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.nio.ByteBuffer;

/**
 * 将控制 WebSocket 的令牌、帧和关闭事件交给绑定器处理。
 * 各回调从会话属性取出同一 {@link WsConnection}，供绑定器按连接身份判断事件归属。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeControlWebSocketHandler extends AbstractWebSocketHandler {

	/** 会话属性键：缓存本连接的 {@link SpringWsConnection}（回调复用同一实例以过 binder 身份比较）。 */
	private static final String ATTR_CONN = SpringWsConnection.class.getName();
	/** {@code Authorization: Bearer <jwt>}（Python {@code java_channel._default_connect} 以此回呈）。 */
	private static final String BEARER_PREFIX = "Bearer ";

	private final CustomizeWsBinder binder;

	public CustomizeControlWebSocketHandler(CustomizeWsBinder binder) {
		this.binder = binder;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		session.setTextMessageSizeLimit(ControlCodec.MAX_CONTROL_BYTES);
		session.setBinaryMessageSizeLimit(64 * 1024);
		SpringWsConnection conn = new SpringWsConnection(session);
		session.getAttributes().put(ATTR_CONN, conn);
		try {
			// acceptHolder 内部 fail-closed：令牌缺失/非法即关闭连接并返回 null（不回显令牌内容）
			String sessionId = binder.acceptHolder(conn, bearerToken(session));
			if (sessionId == null) {
				log.info("[WsEndpoint] 握手令牌被拒，连接已关闭: conn={}", conn.id());
			}
		} catch (RuntimeException e) {
			// 受理期意外(如中继不可用)：fail-closed 关连接，避免半开连接滞留
			log.error("[WsEndpoint] holder 受理异常，关闭连接: conn={} err={}", conn.id(), e.toString());
			conn.close("accept_error");
		}
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		SpringWsConnection conn = conn(session);
		if (conn == null) {
			return; // 未受理(令牌被拒)或已清理
		}
		binder.onHolderText(conn, message.getPayload());
	}

	@Override
	protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
		SpringWsConnection conn = conn(session);
		if (conn == null) {
			return; // 未受理(令牌被拒)或已清理：无归属会话，音频帧丢弃（绝不因二进制帧关连接）
		}
		// 绑定器只在同节点投递 PCM，非法帧头由绑定器丢弃。
		binder.onHolderBinary(conn, payload(message));
	}

	/**
	 * 取出二进制负载为字节数组：Spring {@code BinaryMessage} 以 {@link ByteBuffer} 承载，须复制一份再交给 binder——
	 * 容器可能复用/回收该缓冲，直接持有其 array 会得到被后续帧改写的数据（归档对账将假报缺口）。
	 */
	private static byte[] payload(BinaryMessage message) {
		ByteBuffer buf = message.getPayload();
		byte[] data = new byte[buf.remaining()];
		buf.get(data);
		return data;
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		SpringWsConnection conn = conn(session);
		session.getAttributes().remove(ATTR_CONN);
		if (conn != null) {
			binder.onHolderClose(conn); // 幂等：未受理连接 binder 内部早退
		}
		log.info("[WsEndpoint] holder 连接关闭: conn={} status={}", session.getId(), status);
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		// 传输层错误：记录并关闭；清理在 afterConnectionClosed 统一做(不回显令牌/帧内容)
		log.warn("[WsEndpoint] holder 传输错误，关闭连接: conn={} err={}", session.getId(), exception.toString());
		closeQuietly(session);
	}

	private static SpringWsConnection conn(WebSocketSession session) {
		Object v = session.getAttributes().get(ATTR_CONN);
		return (v instanceof SpringWsConnection c) ? c : null;
	}

	/** 从 {@code Authorization} 头取令牌并剥离可选 {@code Bearer } 前缀（大小写不敏感）；缺失返回 {@code null}。 */
	private static String bearerToken(WebSocketSession session) {
		String header = session.getHandshakeHeaders().getFirst(HttpHeaders.AUTHORIZATION);
		if (header == null) {
			return null;
		}
		String trimmed = header.trim();
		if (trimmed.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
			trimmed = trimmed.substring(BEARER_PREFIX.length()).trim();
		}
		return trimmed;
	}

	private static void closeQuietly(WebSocketSession session) {
		try {
			if (session.isOpen()) {
				session.close(CloseStatus.SERVER_ERROR);
			}
		} catch (Exception e) {
			log.debug("[WsEndpoint] 关闭连接异常(忽略): conn={} err={}", session.getId(), e.toString());
		}
	}
}
