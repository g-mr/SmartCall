package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.relay.*;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

@AutoConfiguration(before = RealtimeRemoteAgentAutoConfiguration.class,
        afterName = "org.redisson.spring.starter.RedissonAutoConfigurationV2")
@Conditional(RemoteAgentConfiguredCondition.class)
@ConditionalOnClass(RedissonClient.class)
@ConditionalOnProperty(prefix = "smart.realtime.routing", name = "transport", havingValue = "redis")
public class RealtimeRemoteRedisAutoConfiguration {
    @Bean @ConditionalOnMissingBean(RealtimeRelayBinder.class)
    RedisRealtimeRelayBinder redisRealtimeRelayBinder(RedissonClient client) { return new RedisRealtimeRelayBinder(client); }
}
