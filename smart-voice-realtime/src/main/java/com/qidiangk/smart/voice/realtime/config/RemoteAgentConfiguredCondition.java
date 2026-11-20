package com.qidiangk.smart.voice.realtime.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** 兼容已有 url 即启用的部署；纯 Java 模式不启动 Agent 端点或连接基础设施。 */
public final class RemoteAgentConfiguredCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        var env = context.getEnvironment();
        String enabled = env.getProperty("smart.realtime.customize.enabled");
        if (enabled != null) {
            return Boolean.parseBoolean(enabled);
        }
        return !env.getProperty("smart.realtime.customize.livekit.url", "").isBlank();
    }
}
