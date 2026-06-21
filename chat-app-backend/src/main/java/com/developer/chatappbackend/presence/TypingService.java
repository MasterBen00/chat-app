package com.developer.chatappbackend.presence;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Typing state in Redis with a short TTL. The TTL is the safety net: if a client
 * disconnects mid-type, the key expires on its own and the indicator self-heals —
 * no stuck "typing…" is possible even without an explicit stop event.
 */
@Service
@RequiredArgsConstructor
public class TypingService {

    private static final String TYPING_KEY = "ws:typing:";   // + convId + ":" + userId
    private static final Duration TTL = Duration.ofSeconds(6);

    private final StringRedisTemplate redis;

    public void start(UUID conversationId, UUID userId) {
        redis.opsForValue().set(key(conversationId, userId), "1", TTL);
    }

    public void stop(UUID conversationId, UUID userId) {
        redis.delete(key(conversationId, userId));
    }

    private String key(UUID conversationId, UUID userId) {
        return TYPING_KEY + conversationId + ":" + userId;
    }
}
