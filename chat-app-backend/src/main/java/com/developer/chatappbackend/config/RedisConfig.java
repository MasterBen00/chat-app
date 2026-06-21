package com.developer.chatappbackend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis wiring. In Phase 2 only the template is exposed; presence and typing
 * (Phase 3) use it for ephemeral, TTL-bound state. Connections are created lazily,
 * so the app still boots if Redis is briefly unavailable.
 */
@Configuration
public class RedisConfig {

    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }
}
