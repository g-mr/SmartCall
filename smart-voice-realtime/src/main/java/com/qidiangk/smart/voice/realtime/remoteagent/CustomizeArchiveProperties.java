package com.qidiangk.smart.voice.realtime.remoteagent;

import lombok.Data;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.Serializable;

/**
 * 轮次 PCM 归档内存上限配置（方案 §6.4 L413）：在单段容量（user 20s／bot 60s）之上再加<b>会话级</b>与<b>节点级</b>
 * 两道总量硬顶，任一超限即立即标记缺口并停止补存该段，<b>不阻塞真实音频播放</b>——轮次留档只是补充，整通录音主档
 * 始终是 Asterisk MixMonitor（§6.4 L419），故宁可诚实留缺口也不为归档挤占通话。
 * <p>
 * 上限是<b>部署级</b>调参项而非按通业务参数，故不进会话快照、不由 Python 感知（与 {@code config.py} 只读部署 env 的
 * 分工一致）。{@link CustomizePcmArchive} 的节点预算是跨本 JVM 所有并发会话的<b>全局计数器</b>，其上限只能在进程内
 * 单点设定，故本 bean 在属性绑定完成后经 {@link #afterPropertiesSet()} 推送一次；用 {@link InitializingBean} 而非
 * {@code @PostConstruct}，与本仓库既有约定保持一致（未引入该注解先例）。
 * <p>
 * 非正值由 {@link CustomizePcmArchive#configureBudget} 回退默认，杜绝 misconfig 把护栏设成 0 而令所有留档立即判缺口。
 *
 * @author mr.g
 * @see CustomizePcmArchive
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
