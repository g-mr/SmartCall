package com.qidiangk.smart.voice.realtime.remoteagent;

import lombok.Data;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.Serializable;

/**
 * 配置轮次 PCM 归档的会话级和节点级缓冲上限。整通录音由 Asterisk MixMonitor 保存。
 *
 * @author mr.g
 */
@Data
@ConfigurationProperties(prefix = "smart.realtime.customize.archive")
public class CustomizeArchiveProperties implements Serializable, InitializingBean {

	/** 会话归档缓冲上限（字节）：单会话 user＋bot 两方向持有量之和的硬顶，默认 8MiB（§6.4 L413）。 */
	private long sessionMaxBytes = 8L * 1024 * 1024;

	/** 节点归档缓冲上限（字节）：本 JVM 所有并发会话归档持有量之和的硬顶，默认 256MiB（§6.4 L413）。 */
	private long nodeMaxBytes = 256L * 1024 * 1024;

	@Override
	public void afterPropertiesSet() {
		CustomizePcmArchive.configureBudget(sessionMaxBytes, nodeMaxBytes);
	}
}
