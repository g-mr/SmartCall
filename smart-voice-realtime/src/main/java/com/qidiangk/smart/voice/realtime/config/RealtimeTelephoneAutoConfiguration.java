package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.api.RealtimeConversations;
import com.qidiangk.smart.voice.realtime.integration.asterisk.RealtimeAgiScript;
import com.qidiangk.smart.voice.realtime.integration.asterisk.PendingConversations;
import com.qidiangk.smart.voice.realtime.integration.asterisk.RealtimeOutboundCalls;
import org.asteriskjava.manager.ManagerConnection;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = RealtimeAutoConfiguration.class,
        beforeName = "com.qidiangk.smart.voice.asterisk.agi.config.AgiConfig")
public class RealtimeTelephoneAutoConfiguration {
    @Bean @ConditionalOnMissingBean
    PendingConversations pendingConversations(RealtimeTelephoneProperties properties) {
        return new PendingConversations(properties.getMaxPendingOutboundCalls());
    }

    @Bean @ConditionalOnMissingBean
    RealtimeOutboundCalls realtimeOutboundCalls(ObjectProvider<ManagerConnection> managers,
            PendingConversations pending, RealtimeTelephoneProperties properties) {
        return new RealtimeOutboundCalls(managers, pending, properties);
    }

    @Bean @ConditionalOnMissingBean
    RealtimeAgiScript realtimeAgiScript(RealtimeConversations conversations, SessionConfigProviderRegistry configurations,
            PendingConversations pending, RealtimeTelephoneProperties properties) {
        return new RealtimeAgiScript(conversations, configurations, pending, properties);
    }
}
