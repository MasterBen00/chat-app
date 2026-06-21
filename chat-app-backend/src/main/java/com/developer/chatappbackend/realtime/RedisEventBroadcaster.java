package com.developer.chatappbackend.realtime;

import com.developer.chatappbackend.websocket.event.WsEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * Multi-instance broadcaster. Publishes every event onto a Redis channel; an
 * instance-local subscriber then relays it to this node's STOMP broker. Because
 * <em>every</em> instance (including the origin) delivers from the subscription,
 * each connected client receives the event exactly once regardless of which node
 * produced it. This is the horizontal scale-out seam.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.ws.relay", havingValue = "redis")
public class RedisEventBroadcaster implements EventBroadcaster, MessageListener {

    public static final String CHANNEL = "chat:relay";

    private final StringRedisTemplate redis;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public RedisEventBroadcaster(StringRedisTemplate redis,
                                 SimpMessagingTemplate messagingTemplate,
                                 ObjectMapper objectMapper) {
        this.redis = redis;
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    /** Relay envelope sent over Redis. {@code userId} non-null => per-user delivery. */
    public record Envelope(String destination, String userId, WsEvent event) {}

    @Override
    public void broadcast(String destination, WsEvent event) {
        publish(new Envelope(destination, null, event));
    }

    @Override
    public void sendToUser(String userId, String destination, WsEvent event) {
        publish(new Envelope(destination, userId, event));
    }

    private void publish(Envelope envelope) {
        redis.convertAndSend(CHANNEL, objectMapper.writeValueAsString(envelope));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            Envelope env = objectMapper.readValue(
                    new String(message.getBody(), StandardCharsets.UTF_8), Envelope.class);
            if (env.userId() != null) {
                messagingTemplate.convertAndSendToUser(env.userId(), env.destination(), env.event());
            } else {
                messagingTemplate.convertAndSend(env.destination(), env.event());
            }
        } catch (Exception ex) {
            log.warn("Failed to relay WS event from Redis: {}", ex.getMessage());
        }
    }
}
