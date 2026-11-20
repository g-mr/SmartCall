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
 * customize 控制面 WS holder 端点（§5.2 L329 单一路径 {@code /ws/realtime}，§6.3 L401 {@code Authorization} 头承载
 * bootstrap/reconnect 令牌）。Python {@code JavaChannel} 经单一 Nginx WSS 落到本实例即成 holder：
 * <ul>
 *   <li>握手后取 {@code Authorization} 令牌（剥 {@code Bearer } 前缀）交 {@link CustomizeWsBinder#acceptHolder} 本地验签受理；</li>
 *   <li>上行文本帧转 {@link CustomizeWsBinder#onHolderText}；上行二进制帧（PCM，§6.4）转 {@link CustomizeWsBinder#onHolderBinary}；
 *       连接关闭转 {@link CustomizeWsBinder#onHolderClose}（幂等）。</li>
 * </ul>
 * <b>只做 WS↔binder 适配，不决策绑定/epoch</b>（权威在 owner，§5.2 L334）。{@link WsConnection} 实例按会话缓存于
 * {@code WebSocketSession} 属性：binder 以身份比较（{@code binding.conn == conn}）认定当前有效连接，各回调须复用同一实例。
 * <p>
 * 上行<b>二进制帧</b>（PCM 归档，§6.4）交 binder 处置：<b>仅 holder==owner 时本地投递</b>，音频绝不进中继（§5.2 L335）；
 * <b>绝不因二进制帧关闭连接</b>（Python 在 {@code audio.start} 描述符后持续发二进制段，帧头非法由 binder 丢弃）。
 *
 * @author mr.g
 */
@Slf4j
public class CustomizeControlWebSocketHandler extends AbstractWebSocketHandler {

    /** 会话属性键：缓存本连接的 {@link SpringWsConnection}（回调复用同一实例以过 binder 身份比较）。 */
    private static final String ATTR_CONN = SpringWsConnection.class.getName();
    /** {@code Authorization: Bearer <jwt>}（Python {@code java_channel._default_connect} 以此回呈，§6.3 L401）。 */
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
        // PCM 归档帧(§6.4)：binder 仅在 holder==owner 时本地投递，音频绝不进中继；帧头非法由 binder 丢弃不关连接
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
