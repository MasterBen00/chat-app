package com.developer.chatappbackend.realtime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/** Wires the {@link RedisEventBroadcaster} as a subscriber on the relay channel. */
@Configuration
@ConditionalOnProperty(name = "app.ws.relay", havingValue = "redis")
public class RedisRelayConfig {

    @Bean
    public RedisMessageListenerContainer relayListenerContainer(
            RedisConnectionFactory connectionFactory, RedisEventBroadcaster broadcaster) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(broadcaster, new ChannelTopic(RedisEventBroadcaster.CHANNEL));
        return container;
    }
}
