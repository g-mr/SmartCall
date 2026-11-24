package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeControlWebSocketHandler;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWebSocketConfig;
import com.qidiangk.smart.voice.realtime.remoteagent.ws.CustomizeWsBinder;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Import;

@AutoConfiguration(after = RealtimeRemoteAgentAutoConfiguration.class)
@Conditional({RemoteAgentConfiguredCondition.class, ServletWsCondition.class})
@ConditionalOnClass(name = {"org.springframework.web.servlet.DispatcherServlet", "jakarta.websocket.server.ServerContainer"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(CustomizeWebSocketConfig.class)
public class RealtimeServletWsAutoConfiguration {
    @Bean @ConditionalOnMissingBean
    CustomizeControlWebSocketHandler customizeControlWebSocketHandler(CustomizeWsBinder binder) {
        return new CustomizeControlWebSocketHandler(binder);
    }
}
