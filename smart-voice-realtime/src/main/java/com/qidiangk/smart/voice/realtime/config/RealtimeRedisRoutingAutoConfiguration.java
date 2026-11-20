package com.qidiangk.smart.voice.realtime.config;

import com.qidiangk.smart.voice.realtime.routing.*;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/** 仅 redis 模式激活；复用 JPower 的连接工厂和 RedissonClient，缺少依赖时启动失败。 */
@AutoConfiguration(afterName = {"top.jpower.core.redis.config.RedisConfig",
        "org.redisson.spring.starter.RedissonAutoConfigurationV2"}, before = RealtimeAutoConfiguration.class)
@ConditionalOnClass(name = {"org.redisson.api.RedissonClient", "org.springframework.data.redis.core.StringRedisTemplate"})
@ConditionalOnProperty(prefix = "smart.realtime.routing", name = "transport", havingValue = "redis")
public class RealtimeRedisRoutingAutoConfiguration {
    @Bean @ConditionalOnMissingBean(SessionDirectory.class)
    RedisSessionDirectory redisSessionDirectory(RedisConnectionFactory factory, RealtimeNodeIdentity identity,
            RealtimeRoutingProperties props) {
        // 模板不作为全局 Bean：复用连接、不覆盖宿主 serializer、不走业务前缀包装。
        return new RedisSessionDirectory(new StringRedisTemplate(factory), identity, props);
    }

    @Bean @ConditionalOnMissingBean(RealtimeCommandTransport.class)
    RedisCommandTransport redisCommandTransport(RedissonClient client, RealtimeNodeIdentity identity,
            RealtimeRoutingProperties props, ObjectProvider<RealtimeCommandRouter> router) {
        return new RedisCommandTransport(client, identity, props, router::getObject);
    }
}
