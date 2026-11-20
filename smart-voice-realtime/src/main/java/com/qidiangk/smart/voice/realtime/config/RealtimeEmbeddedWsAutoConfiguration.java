package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.EmbeddedAgentWebSocketServer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

@AutoConfiguration(after = RealtimeRemoteAgentAutoConfiguration.class)
@Conditional({RemoteAgentConfiguredCondition.class, EmbeddedWsCondition.class})
public class RealtimeEmbeddedWsAutoConfiguration {
    @Bean @ConditionalOnMissingBean
    EmbeddedAgentWebSocketServer embeddedAgentWebSocketServer(CustomizeWsBinder binder, RemoteAgentWsProperties properties) {
        return new EmbeddedAgentWebSocketServer(binder, properties);
    }
}
