package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.RealtimeSessionRegistry;
import com.qidiangk.smart.voice.realtime.routing.*;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** 归属目录、命令路由和会话生命周期统一装配；默认 local 无外部连接。 */
@AutoConfiguration(before = RealtimeAutoConfiguration.class)
@EnableConfigurationProperties(RealtimeRoutingProperties.class)
public class RealtimeRoutingAutoConfiguration {
    @Bean @ConditionalOnMissingBean
    RealtimeNodeIdentity realtimeNodeIdentity(RealtimeRoutingProperties props) { return new RealtimeNodeIdentity(props); }

    @Bean @ConditionalOnMissingBean(SessionDirectory.class)
    @ConditionalOnProperty(prefix = "smart.realtime.routing", name = "transport", havingValue = "local", matchIfMissing = true)
    SessionDirectory localSessionDirectory(RealtimeNodeIdentity identity) { return new LocalSessionDirectory(identity); }

    @Bean @ConditionalOnMissingBean(RealtimeCommandTransport.class)
    @ConditionalOnProperty(prefix = "smart.realtime.routing", name = "transport", havingValue = "local", matchIfMissing = true)
    RealtimeCommandTransport localCommandTransport() {
        return cmd -> RealtimeCommandResult.rejected(cmd.getCommandId(), "local模式不接受远端管理命令");
    }

    @Bean @ConditionalOnMissingBean
    RoutingSessionLifecycle routingSessionLifecycle(SessionDirectory directory, RealtimeNodeIdentity identity) {
        return new RoutingSessionLifecycle(directory, identity);
    }

    @Bean @ConditionalOnMissingBean
    RealtimeCommandRouter realtimeCommandRouter(RealtimeNodeIdentity identity, RealtimeRoutingProperties props,
            SessionDirectory directory, RealtimeSessionRegistry registry, RealtimeCommandTransport transport) {
        return new RealtimeCommandRouter(identity, props, directory, registry, transport);
    }
}
