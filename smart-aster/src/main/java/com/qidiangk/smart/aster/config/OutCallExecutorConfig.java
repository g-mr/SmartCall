package com.qidiangk.smart.aster.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 外呼专用线程池配置。
 * @author mr.g
 */
@Configuration
public class OutCallExecutorConfig {

    /**
     * 外呼任务主循环线程池 Bean 名称
     */
    public static final String OUT_TASK_EXECUTOR = "outTaskExecutor";

    /**
     * 外呼单通呼叫线程池 Bean 名称
     */
    public static final String OUT_CALL_EXECUTOR = "outCallExecutor";

    /**
     * 应用通用异步线程池。
     */
    @Primary
    @Bean("taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor(
            @Value("${spring.task.execution.pool.core-size:8}") int coreSize,
            @Value("${spring.task.execution.pool.max-size:2147483647}") int maxSize,
            @Value("${spring.task.execution.pool.queue-capacity:2147483647}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setThreadNamePrefix("task-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 任务主循环线程池：每个运行中的外呼任务占用一个线程，直至任务跑完。
     */
    @Bean(OUT_TASK_EXECUTOR)
    public ThreadPoolTaskExecutor outTaskExecutor(
            @Value("${out-call.task.core-size:2}") int coreSize,
            @Value("${out-call.task.max-size:64}") int maxSize) {
        return buildExecutor("out-task-", coreSize, maxSize);
    }

    /**
     * 单通呼叫线程池：每个呼叫阻塞等待挂机（受 CallServiceImpl 硬超时约束），并发上限约等于所有任务的机器人并发之和。
     */
    @Bean(OUT_CALL_EXECUTOR)
    public ThreadPoolTaskExecutor outCallExecutor(
            @Value("${out-call.call.core-size:8}") int coreSize,
            @Value("${out-call.call.max-size:256}") int maxSize) {
        return buildExecutor("out-call-", coreSize, maxSize);
    }

    private ThreadPoolTaskExecutor buildExecutor(String threadNamePrefix, int coreSize, int maxSize) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        // 队列容量为 0 => 使用 SynchronousQueue，阻塞任务直接扩容到 maxPoolSize，避免在无界队列中被饿死
        executor.setQueueCapacity(0);
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setThreadNamePrefix(threadNamePrefix);
        // 池满时抛出 RejectedExecutionException，由调用方感知并释放锁/信号量后下一轮重试
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
