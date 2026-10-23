package com.qidiangk.smart.aster.config;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.aop.interceptor.SimpleAsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 异步执行默认线程池配置。
 * <p>容器内存在多个 {@code TaskExecutor} bean（outTaskExecutor、outCallExecutor、applicationTaskExecutor、taskScheduler），
 * 裸 {@code @Async} 首次调用时 Spring 会用 {@code getBean(TaskExecutor.class)} 解析唯一默认线程池而抛
 * {@code NoUniqueBeanDefinitionException}（DEBUG 日志）后回退。此处显式提供默认线程池，
 * 使裸 {@code @Async} 确定性地使用 {@code @Primary} 的 {@code taskExecutor}，消除歧义查找。
 * <p>带限定名的 {@code @Async("xxx")} 仍解析各自的线程池，不受影响。
 *
 * @author mr.g
 */
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    private final ThreadPoolTaskExecutor taskExecutor;

    public AsyncConfig(@Qualifier("taskExecutor") ThreadPoolTaskExecutor taskExecutor) {
        this.taskExecutor = taskExecutor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return taskExecutor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return new SimpleAsyncUncaughtExceptionHandler();
    }
}
