package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import com.qidiangk.smart.voice.realtime.config.RemoteAgentWsProperties;
import org.java_websocket.WebSocket;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.springframework.context.SmartLifecycle;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** 非 Servlet 项目使用的独立控制端口；协议/Binder 与 Servlet 接入完全相同。 */
public final class EmbeddedAgentWebSocketServer implements SmartLifecycle {
    private final CustomizeWsBinder binder;
    private final RemoteAgentWsProperties properties;
    private WebSocketServer server;
    private volatile boolean running;

    public EmbeddedAgentWebSocketServer(CustomizeWsBinder binder, RemoteAgentWsProperties properties) {
        this.binder = binder; this.properties = properties;
    }

    @Override public synchronized void start() {
        if (running) { return; }
        var ready = new CompletableFuture<Void>();
        server = new WebSocketServer(new InetSocketAddress(properties.getBindAddress(), properties.getPort()), 2,
                List.of(new Draft_6455(List.of(), List.of(new org.java_websocket.protocols.Protocol("")), 1024 * 1024))) {
            @Override public void onStart() { ready.complete(null); }
            @Override public void onOpen(WebSocket socket, ClientHandshake handshake) {
                if (!properties.getPath().equals(handshake.getResourceDescriptor())) {
                    socket.close(1008, "invalid_path"); return;
                }
                var connection = new EmbeddedConnection(socket);
                socket.setAttachment(connection);
                String authorization = handshake.getFieldValue("Authorization");
                String token = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                        ? authorization.substring(7).trim() : null;
                binder.acceptHolder(connection, token);
            }
            @Override public void onMessage(WebSocket socket, String text) {
                EmbeddedConnection connection = socket.getAttachment();
                if (connection == null) { socket.close(1008, "unbound"); return; }
                if (text.getBytes(StandardCharsets.UTF_8).length > 1024 * 1024) {
                    connection.close("control_frame_too_large"); return;
                }
                binder.onHolderText(connection, text);
            }
            @Override public void onMessage(WebSocket socket, ByteBuffer bytes) {
                EmbeddedConnection connection = socket.getAttachment();
                if (connection == null) { socket.close(1008, "unbound"); return; }
                if (bytes.remaining() > 64 * 1024) { connection.close("binary_frame_too_large"); return; }
                byte[] frame = new byte[bytes.remaining()]; bytes.get(frame);
                binder.onHolderBinary(connection, frame);
            }
            @Override public void onClose(WebSocket socket, int code, String reason, boolean remote) {
                EmbeddedConnection connection = socket.getAttachment();
                if (connection != null) { binder.onHolderClose(connection); }
            }
            @Override public void onError(WebSocket socket, Exception error) {
                if (!ready.isDone()) { ready.completeExceptionally(error); }
                if (socket != null) { socket.close(1011, "transport_error"); }
            }
        };
        server.setReuseAddr(true);
        server.setConnectionLostTimeout(20);
        server.start();
        try { ready.get(5, TimeUnit.SECONDS); running = true; }
        catch (Exception failure) { stop(); throw new IllegalStateException("Agent WS 监听启动失败", failure); }
    }

    public int port() { return server == null ? properties.getPort() : server.getPort(); }

    @Override public synchronized void stop() {
        running = false;
        if (server == null) { return; }
        try { server.stop(2000, "server_shutdown"); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        finally { server = null; }
    }
    @Override public boolean isRunning() { return running; }

    private static final class EmbeddedConnection implements WsConnection {
        private final String id = UUID.randomUUID().toString();
        private final WebSocket socket;
        private long queuedBytes;
        private EmbeddedConnection(WebSocket socket) { this.socket = socket; }
        @Override public String id() { return id; }
        @Override public boolean isOpen() { return socket.isOpen(); }
        @Override public synchronized void sendText(String json) {
            if (!socket.hasBufferedData()) { queuedBytes = 0; }
            queuedBytes += json.getBytes(StandardCharsets.UTF_8).length;
            if (queuedBytes > 2 * 1024 * 1024) { close("slow_consumer"); return; }
            try { socket.send(json); }
            catch (RuntimeException failure) { close("write_failed"); }
        }
        @Override public void close(String reason) { socket.close(1000, reason); }
    }
}
