package com.qidiangk.smart.voice.realtime.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

public final class ServletWsCondition implements Condition {
    @Override public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String mode = context.getEnvironment().getProperty("smart.realtime.customize.ws.mode", "auto");
        return "auto".equalsIgnoreCase(mode) || "servlet".equalsIgnoreCase(mode);
    }
}
