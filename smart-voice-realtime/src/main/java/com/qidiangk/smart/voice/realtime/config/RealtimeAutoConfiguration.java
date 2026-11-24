package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.RealtimeSessionRegistry;
import com.qidiangk.smart.voice.realtime.RealtimeSessionRunner;
import com.qidiangk.smart.voice.realtime.RealtimeSessionLifecycle;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelAdapter;
import com.qidiangk.smart.voice.realtime.model.RealtimeModelAdapterFactory;
import com.qidiangk.smart.voice.realtime.transfer.RealtimeTransferExecutor;
import com.qidiangk.smart.voice.realtime.api.RealtimeConversations;
import com.qidiangk.smart.voice.realtime.api.RealtimeCallExtensions;
import com.qidiangk.smart.voice.realtime.function.FunctionCallHandler;
import com.qidiangk.smart.voice.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.smart.voice.realtime.record.RealtimeCallRecorder;
import com.qidiangk.smart.voice.realtime.api.RealtimeSessionConfigProvider;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AsteriskTransferOperations;
import com.qidiangk.smart.voice.realtime.integration.asterisk.QueueTransferListener;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AmiChannelClassifier;
import com.qidiangk.smart.voice.realtime.integration.asterisk.AsteriskBridgeProperties;
import com.qidiangk.smart.voice.realtime.integration.asterisk.RealtimeOutboundCalls;
import com.qidiangk.smart.voice.realtime.integration.livekit.LiveKitProperties;
import com.qidiangk.smart.voice.realtime.remoteagent.RemoteAgentRuntime;
import com.qidiangk.smart.voice.realtime.routing.SessionDirectory;
import com.qidiangk.smart.voice.realtime.routing.RealtimeCommandRouter;
import org.asteriskjava.manager.ManagerConnection;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import java.util.List;

/** 仅注册无外部副作用的通用组件，不扫描宿主、不启动电话或模型连接。 */
@AutoConfiguration(beforeName = "com.qidiangk.smart.voice.asterisk.ami.AmiConfig")
@EnableConfigurationProperties({RealtimeTelephoneProperties.class, LiveKitProperties.class, AsteriskBridgeProperties.class})
public class RealtimeAutoConfiguration {
    @Bean @ConditionalOnMissingBean
    RealtimeCallExtensions realtimeCallExtensions(List<RealtimeTurnInterceptor> interceptors,
            List<FunctionCallHandler> handlers, List<RealtimeCallRecorder> recorders) {
        return new RealtimeCallExtensions(interceptors, handlers,
                record -> recorders.forEach(recorder -> recorder.record(record)));
    }
    @Bean @ConditionalOnMissingBean
    SessionConfigProviderRegistry sessionConfigProviderRegistry(List<RealtimeSessionConfigProvider> providers,
            RealtimeTelephoneProperties properties) {
        return new SessionConfigProviderRegistry(providers, properties);
    }

    @Bean @ConditionalOnMissingBean
    QueueTransferListener queueTransferListener() { return new QueueTransferListener(); }

    @Bean @ConditionalOnMissingBean
    AsteriskTransferOperations asteriskTransferOperations(QueueTransferListener listener) {
        return new AsteriskTransferOperations(listener);
    }

    @Bean @ConditionalOnMissingBean(RealtimeTransferExecutor.class)
    RealtimeTransferExecutor realtimeTransferExecutor(AsteriskTransferOperations operations) {
        return operations::transfer;
    }

    @Bean @ConditionalOnMissingBean
    AmiChannelClassifier amiChannelClassifier(LiveKitProperties properties, AsteriskBridgeProperties bridge) {
        return new AmiChannelClassifier(bridge, properties);
    }
    @Bean
    @ConditionalOnMissingBean
    RealtimeSessionRegistry realtimeSessionRegistry(List<RealtimeSessionLifecycle> lifecycles) {
        return new RealtimeSessionRegistry(lifecycles);
    }

    @Bean
    @ConditionalOnMissingBean
    RealtimeModelAdapterFactory realtimeModelAdapterFactory(List<RealtimeModelAdapter> adapters) {
        return new RealtimeModelAdapterFactory(adapters);
    }

    @Bean
    @ConditionalOnMissingBean
    RealtimeSessionRunner realtimeSessionRunner(RealtimeTransferExecutor executor, RealtimeSessionRegistry registry) {
        return new RealtimeSessionRunner(executor, registry);
    }

    @Bean @ConditionalOnMissingBean
    RealtimeConversations realtimeConversations(RealtimeModelAdapterFactory adapters, RealtimeSessionRunner runner,
            ObjectProvider<ManagerConnection> managers, ObjectProvider<RemoteAgentRuntime> remote,
            ObjectProvider<SessionDirectory> directories, ObjectProvider<RealtimeCommandRouter> routers,
            ObjectProvider<RealtimeCallExtensions> defaults, ObjectProvider<RealtimeOutboundCalls> outbound) {
        return new RealtimeConversations(adapters, runner, managers, remote, directories, routers, defaults, outbound);
    }
}
