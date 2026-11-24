package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.remoteagent.*;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import com.qidiangk.smart.voice.realtime.relay.*;
import com.qidiangk.smart.voice.realtime.integration.livekit.*;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AsteriskBridgeProperties;
import com.qidiangk.smart.voice.realtime.routing.RealtimeNodeIdentity;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

@AutoConfiguration(before = RealtimeAutoConfiguration.class, after = RealtimeRoutingAutoConfiguration.class)
@Conditional(RemoteAgentConfiguredCondition.class)
@EnableConfigurationProperties({LiveKitProperties.class, CustomizeArchiveProperties.class, RemoteAgentWsProperties.class})
public class RealtimeRemoteAgentAutoConfiguration {
    @Bean @ConditionalOnMissingBean(RealtimeRelayBinder.class)
    @ConditionalOnProperty(prefix = "smart.realtime.routing", name = "transport", havingValue = "local", matchIfMissing = true)
    LocalRealtimeRelayBinder localRealtimeRelayBinder() { return new LocalRealtimeRelayBinder(); }

    @Bean @ConditionalOnMissingBean
    RealtimeRelayTransport realtimeRelayTransport(RealtimeRelayBinder binder) { return new RealtimeRelayTransport(binder); }
    @Bean @ConditionalOnMissingBean
    CustomizeWsBinder customizeWsBinder(RealtimeRelayTransport relay, RealtimeNodeIdentity identity) {
        return new CustomizeWsBinder(relay, identity);
    }
    @Bean @ConditionalOnMissingBean
    LiveKitClient liveKitClient(LiveKitProperties properties) { return new LiveKitClient(properties); }
    @Bean @ConditionalOnMissingBean
    CustomizeSnapshotAssembler customizeSnapshotAssembler() { return new CustomizeSnapshotAssembler(); }
    @Bean @ConditionalOnMissingBean
    CustomizeRoomDialerRegistry customizeRoomDialerRegistry() { return new CustomizeRoomDialerRegistry(); }
    @Bean @ConditionalOnMissingBean
    CustomizeRealtimeAdapter customizeRealtimeAdapter(CustomizeWsBinder binder, LiveKitClient livekit,
            CustomizeSnapshotAssembler assembler, RealtimeNodeIdentity identity, CustomizeRoomDialerRegistry registry) {
        return new CustomizeRealtimeAdapter(binder, livekit, assembler, identity, registry);
    }
    @Bean @ConditionalOnMissingBean
    RemoteAgentRuntime remoteAgentRuntime(LiveKitProperties properties, LiveKitClient livekit,
            CustomizeWsBinder binder, CustomizeRoomDialerRegistry registry, AsteriskBridgeProperties bridge) {
        return new RemoteAgentRuntime(properties, livekit, binder, registry, bridge);
    }
}
