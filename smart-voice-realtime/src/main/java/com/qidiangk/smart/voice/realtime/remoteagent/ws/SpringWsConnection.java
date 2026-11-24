package com.qidiangk.smart.voice.realtime.remoteagent.ws;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Objects;

/**
 * {@link WsConnection} 的 Spring/Undertow 生产实现（L7 holder 端点，§5.2 L329／§6.3 L405）。包装一条
 * {@link WebSocketSession}，以 {@link ConcurrentWebSocketSessionDecorator} <b>串行化下行写入</b>：控制面下行可能由
 * AGI 线程（{@code sendControl} 短路直投）与中继回调线程（跨节点 Redis 派发）并发触发，而 {@code WebSocketSession}
 * 写入非线程安全。装饰器同时提供<b>有界缓冲＋慢消费超限自关</b>，避免阻塞中继派发线程波及其他会话。
 * <p>
 * {@code id/isOpen/sendText/close} 一一委托；下行失败只记录不冒泡（连接交由 close/心跳收敛），日志<b>不含帧内容</b>
 * （下行控制帧可能含 hello 模型配置，§6.3 L401）。
 *
 * @author mr.g
 */
@Slf4j
public class SpringWsConnection implements WsConnection {

    /** 单帧写入超时（ms）：超过即判慢消费，装饰器关闭连接触发 Python 重连（§7 recovery）。 */
    private static final int SEND_TIME_LIMIT_MS = 10_000;
    /** 下行缓冲上限（字节）：控制帧为小 JSON，512KiB 足够宽松；溢出即关连接而非无限堆积。 */
    // ponytail: 512KiB/10s 为经验值；若下行控制帧变大(如批量 resync 快照)再按 MAX_CONTROL_BYTES(1MiB)上调
    private static final int BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;
    /** RFC6455 close 原因 ≤123 字节，留余量截断到 100 字符，防非法关闭帧。 */
    private static final int MAX_CLOSE_REASON_CHARS = 100;

    private final WebSocketSession session;

    public SpringWsConnection(WebSocketSession session) {
        Objects.requireNonNull(session, "SpringWsConnection 缺 WebSocketSession");
        this.session = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT_BYTES);
    }

    @Override
    public String id() {
        return session.getId();
    }

    @Override
    public boolean isOpen() {
        return session.isOpen();
    }

    @Override
    public void sendText(String json) {
        try {
            session.sendMessage(new TextMessage(json));
        } catch (IOException | RuntimeException e) {
            // 下行写入失败(含装饰器超限 SessionLimitExceededException)不冒泡到中继派发线程；连接状态由装饰器自关＋心跳收敛
            log.warn("[WsConn] 下行写入失败(不回显帧内容): conn={} err={}", id(), e.toString());
        }
    }

    @Override
    public void close(String reason) {
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.NORMAL.withReason(closeReason(reason)));
            }
        } catch (IOException | RuntimeException e) {
            log.debug("[WsConn] 关闭连接异常(忽略): conn={} err={}", id(), e.toString());
        }
    }

    private static String closeReason(String reason) {
        if (reason == null) {
            return "closed";
        }
        String r = reason.trim();
        return r.length() > MAX_CLOSE_REASON_CHARS ? r.substring(0, MAX_CLOSE_REASON_CHARS) : r;
    }
}
