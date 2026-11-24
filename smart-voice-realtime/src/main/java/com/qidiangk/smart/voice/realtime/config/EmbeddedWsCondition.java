package com.qidiangk.smart.voice.realtime.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.web.context.WebApplicationContext;

public final class EmbeddedWsCondition implements Condition {
    @Override public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String mode = context.getEnvironment().getProperty("smart.realtime.customize.ws.mode", "auto");
        return "embedded".equalsIgnoreCase(mode) || ("auto".equalsIgnoreCase(mode)
                && !(context.getResourceLoader() instanceof WebApplicationContext));
    }
}
