package com.qidiangk.smart.aster.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 知识库检索专用执行器配置。
 * <p>
 * 通道 I 多库并行检索属 <b>I/O 密集</b>（Feign / HTTP 阻塞），采用 JDK 21 虚拟线程「每任务一线程」执行器：
 * 无需定容 / 排队 / 拒绝策略，可支撑高并发检索，配合 {@code invokeAll} 的整体超时与每个检索器自身的请求超时双重兜底。
 * <p>
 * 关于「禁 JDK {@code Executors} 工厂」约定（记忆《Hutool 线程创建规范》）：该约定针对的是
 * {@code newFixedThreadPool} 等的<b>无界队列 / 不可控平台线程</b>问题；虚拟线程「每任务一线程」不存在此问题，
 * 且 Hutool 无对应工厂，故此处按 JDK 21 惯用法显式使用 {@link Executors#newVirtualThreadPerTaskExecutor()}（已放开该限制）。
 * <p>
 * <b>JDK 21 pinning 注意</b>：虚拟线程在 {@code synchronized} 内做阻塞 I/O 会钉住载体线程
 * （{@code HttpURLConnection} 系客户端——Hutool {@code HttpUtil}、Feign 默认客户端底层——可能触发），
 * 最坏退化为类平台线程行为、<b>不会 hang</b>（受各检索器请求超时约束）；JDK 24（JEP 491）彻底修复。
 * 上线前可用 {@code -Djdk.tracePinnedThreads=full} 压测观察。
 *
 * @author mr.g
 */
@Configuration
public class KbExecutorConfig {

    /** 知识库并行检索执行器 Bean 名称 */
    public static final String KB_RETRIEVAL_EXECUTOR = "kbRetrievalExecutor";

    /**
     * 知识库并行检索执行器（虚拟线程，每任务一线程，全局共享）。
     * <p>
     * {@code destroyMethod = "shutdown"}：容器关闭时有序停止接收新任务（非阻塞，不等待在途检索，
     * 检索任务本身受 {@code RETRIEVE_TIMEOUT_MS} 与各检索器请求超时约束，短生命周期）。
     */
    @Bean(name = KB_RETRIEVAL_EXECUTOR, destroyMethod = "shutdown")
    public ExecutorService kbRetrievalExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
