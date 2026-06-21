package com.developer.chatappbackend.presence;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Presence tracked in Redis so it is correct across multiple app instances.
 * A user may hold several concurrent sessions (tabs/devices); they are "online"
 * while at least one session is live. {@code lastSeen} is stamped on going offline.
 */
@Service
@RequiredArgsConstructor
public class PresenceService {

    private static final String SESSIONS_KEY = "ws:sessions:";   // + userId  -> Set<sessionId>
    private static final String ONLINE_KEY = "ws:online";        //           -> Set<userId>
    private static final String LAST_SEEN_KEY = "ws:lastseen:";  // + userId  -> epochMillis

    private final StringRedisTemplate redis;

    /** @return true if this connection transitioned the user from offline → online. */
    public boolean onConnect(UUID userId, String sessionId) {
        Long size = redis.opsForSet().add(SESSIONS_KEY + userId, sessionId);
        Long total = redis.opsForSet().size(SESSIONS_KEY + userId);
        boolean becameOnline = total != null && total == 1L;
        if (becameOnline) {
            redis.opsForSet().add(ONLINE_KEY, userId.toString());
        }
        return becameOnline && size != null;
    }

    /** @return true if this disconnect transitioned the user from online → offline. */
    public boolean onDisconnect(UUID userId, String sessionId) {
        redis.opsForSet().remove(SESSIONS_KEY + userId, sessionId);
        Long total = redis.opsForSet().size(SESSIONS_KEY + userId);
        boolean becameOffline = total == null || total == 0L;
        if (becameOffline) {
            redis.opsForSet().remove(ONLINE_KEY, userId.toString());
            redis.opsForValue().set(LAST_SEEN_KEY + userId, String.valueOf(Instant.now().toEpochMilli()));
        }
        return becameOffline;
    }

    public boolean isOnline(UUID userId) {
        Boolean member = redis.opsForSet().isMember(ONLINE_KEY, userId.toString());
        return Boolean.TRUE.equals(member);
    }

    public Set<UUID> onlineUserIds() {
        Set<String> members = redis.opsForSet().members(ONLINE_KEY);
        if (members == null) {
            return Set.of();
        }
        return members.stream().map(UUID::fromString).collect(Collectors.toSet());
    }

    public Instant lastSeen(UUID userId) {
        String value = redis.opsForValue().get(LAST_SEEN_KEY + userId);
        return value == null ? null : Instant.ofEpochMilli(Long.parseLong(value));
    }
}
