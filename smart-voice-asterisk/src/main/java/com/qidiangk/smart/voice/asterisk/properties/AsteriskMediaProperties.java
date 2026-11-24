package com.qidiangk.smart.voice.asterisk.properties;

import cn.hutool.core.net.NetUtil;
import cn.hutool.core.text.StrPool;
import cn.hutool.core.util.StrUtil;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Asterisk 媒体配置
 *
 * @author mr.g
 */
@Data
@ConfigurationProperties(prefix = "asterisk.media")
public class AsteriskMediaProperties {

    /**
     * 实时媒体流配置
     */
    private Stream stream = new Stream();

    @Data
    public static class Stream {
        /**
         * 向 Asterisk 声明的 AudioSocket 服务地址（Asterisk 服务器必须能访问到该地址），
         * 为空时自动获取本机IP；Asterisk 与应用不在同一台机器时必须显式配置
         */
        private String host;
        /**
         * AudioSocket 服务监听地址
         */
        private String bindAddress = "0.0.0.0";
        /**
         * AudioSocket 服务监听端口
         */
        private int port = 8091;
        /**
         * 执行 AudioSocket 应用后，等待 Asterisk 反向连接建立会话的超时时间（毫秒）
         */
        private long connectTimeout = 5000;
        /** 等待 AudioSocket EXEC 退出、归还 AGI 命令通道的上限（毫秒）。 */
        private long commandReleaseTimeout = 5000;
    }

    /**
     * 获取向 Asterisk 声明的服务地址（host:port）
     */
    public String getStreamAddress() {
        String host = StrUtil.isBlank(stream.getHost()) ? NetUtil.getLocalhostStr() : stream.getHost();
        return host + StrPool.COLON + stream.getPort();
    }

}
