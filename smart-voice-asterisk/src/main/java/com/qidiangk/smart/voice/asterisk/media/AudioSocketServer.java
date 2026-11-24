package com.qidiangk.smart.voice.asterisk.media;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.thread.ThreadUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import com.qidiangk.smart.voice.asterisk.properties.AsteriskMediaProperties;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * AudioSocket 服务端
 * <br />
 * 监听 TCP 端口，接收 Asterisk 执行 {@code AudioSocket(uuid, host:port)} 应用后的反向连接：
 * <ol>
 *   <li>读取握手消息（0x01 + UUID）</li>
 *   <li>按 UUID 匹配到等待中的 AGI 通话</li>
 *   <li>移交给 {@link MediaStreamSession} 进行双向音频流处理</li>
 * </ol>
 *
 * @author mr.g
 */
@Slf4j
@RequiredArgsConstructor
public class AudioSocketServer implements SmartLifecycle {

    private final AsteriskMediaProperties properties;
    private final AudioSocketSessionManager sessionManager;

    private volatile ServerSocket serverSocket;
    private volatile boolean running = false;

    @Override
    public void start() {
        AsteriskMediaProperties.Stream stream = properties.getStream();
        try {
            serverSocket = new ServerSocket(stream.getPort(), 128, InetAddress.getByName(stream.getBindAddress()));
        } catch (IOException e) {
            log.error("AudioSocket 实时媒体流服务启动失败，端口[{}]被占用或地址无效==>>{}", stream.getPort(), e.getMessage());
            return;
        }
        running = true;
        ThreadUtil.execute(this::acceptLoop);
        log.info("AudioSocket 实时媒体流服务已启动，监听[{}:{}]，向 Asterisk 声明地址[{}]",
                stream.getBindAddress(), stream.getPort(), properties.getStreamAddress());
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                ThreadUtil.execute(() -> handle(socket));
            } catch (IOException e) {
                if (running) {
                    log.error("AudioSocket 接受连接异常==>>{}", e.getMessage());
                }
            }
        }
    }

    private void handle(Socket socket) {
        String uuid = null;
        try {
            // 低延迟关键：禁用 Nagle 算法，避免小音频帧被攒包
            socket.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));

            // 第一条消息必须是握手消息（0x01 + UUID）
            int kind = in.read();
            if (kind != AudioSocketProtocol.KIND_UUID) {
                log.warn("AudioSocket 首包不是握手消息[kind={}]，关闭连接", kind);
                return;
            }
            int len = in.readUnsignedShort();
            byte[] payload = new byte[len];
            in.readFully(payload);
            uuid = AudioSocketProtocol.parseUuid(payload);

            AudioSocketConnection connection = new AudioSocketConnection(socket, uuid, in);
            if (sessionManager.accept(uuid, connection)) {
                connection.startReader();
            } else {
                connection.close();
            }
        } catch (IOException e) {
            log.warn("AudioSocket 握手失败[uuid={}]==>>{}", uuid, e.getMessage());
            IoUtil.close(socket);
        }
    }

    @Override
    public void stop() {
        running = false;
        IoUtil.close(serverSocket);
        log.info("AudioSocket 实时媒体流服务已停止");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

}
