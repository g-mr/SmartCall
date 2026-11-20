package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * AudioSocket 会话管理器
 * <br />
 * AGI 侧执行 {@code AudioSocket(uuid, host:port)} 应用前先注册 UUID 等待者，
 * Asterisk 反向连接并发送握手消息后，按 UUID 精确匹配到对应通话（支持高并发多通话）。
 *
 * @author mr.g
 */
@Slf4j
public class AudioSocketSessionManager {

    private final Map<String, CompletableFuture<AudioSocketConnection>> waiters = new ConcurrentHashMap<>();

    /**
     * 注册一个等待建立的会话
     *
     * @return 标准格式 UUID，作为 AudioSocket 应用的第一个参数传给 Asterisk
     */
    public String register() {
        String uuid = IdUtil.fastUUID();
        waiters.put(uuid, new CompletableFuture<>());
        return uuid;
    }

    /**
     * 阻塞等待 Asterisk 连接建立
     *
     * @param uuid      注册的 UUID
     * @param timeoutMs 超时时间（毫秒）
     * @return 已建立的连接
     */
    public AudioSocketConnection await(String uuid, long timeoutMs) throws InterruptedException, TimeoutException {
        CompletableFuture<AudioSocketConnection> future = waiters.get(uuid);
        if (future == null) {
            throw new IllegalStateException("UUID 未注册: " + uuid);
        }
        try {
            AudioSocketConnection connection = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            if (!waiters.remove(uuid, future)) {
                throw new CancellationException("AudioSocket 会话已取消");
            }
            return connection;
        } catch (ExecutionException e) {
            throw new IllegalStateException("AudioSocket 连接建立失败", e.getCause());
        } finally {
            if (waiters.remove(uuid, future)) {
                discard(future);
            }
        }
    }

    /**
     * 取消注册（超时或放弃等待时调用）
     */
    public void unregister(String uuid) {
        CompletableFuture<AudioSocketConnection> future = waiters.remove(uuid);
        if (future != null) {
            discard(future);
        }
    }

    private void discard(CompletableFuture<AudioSocketConnection> future) {
        future.thenAccept(AudioSocketConnection::close);
        future.cancel(true);
    }

    /**
     * AudioSocket 应用执行失败时让等待者快速失败
     */
    public void fail(String uuid, Throwable cause) {
        CompletableFuture<AudioSocketConnection> future = waiters.get(uuid);
        if (future != null) {
            future.completeExceptionally(cause);
        }
    }

    /**
     * 由 {@link AudioSocketServer} 在收到握手消息后回调，按 UUID 匹配等待者
     *
     * @return true=匹配成功；false=无对应等待者（连接应被关闭）
     */
    public boolean accept(String uuid, AudioSocketConnection connection) {
        CompletableFuture<AudioSocketConnection> future = waiters.get(uuid);
        if (future == null) {
            log.warn("收到未注册的 AudioSocket 连接[uuid={}]", uuid);
            return false;
        }
        return future.complete(connection);
    }

}
