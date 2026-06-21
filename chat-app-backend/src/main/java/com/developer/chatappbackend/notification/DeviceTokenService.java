package com.developer.chatappbackend.notification;

import com.developer.chatappbackend.common.Uuids;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenRepository repository;

    /** Idempotent: re-registering a known token reassigns it to the caller and refreshes it. */
    @Transactional
    public void register(UUID userId, String token, Platform platform) {
        DeviceToken entity = repository.findByToken(token).orElseGet(DeviceToken::new);
        if (entity.getId() == null) {
            entity.setId(Uuids.v7());
            entity.setToken(token);
        }
        entity.setUserId(userId);
        entity.setPlatform(platform);
        entity.setLastSeenAt(Instant.now());
        repository.save(entity);
    }

    @Transactional
    public void unregister(UUID userId, String token) {
        repository.deleteByUserIdAndToken(userId, token);
    }

    @Transactional(readOnly = true)
    public List<String> tokensFor(UUID userId) {
        return repository.findByUserId(userId).stream().map(DeviceToken::getToken).toList();
    }

    /** Prune tokens FCM reported as unregistered/invalid. */
    @Transactional
    public void prune(Collection<String> tokens) {
        if (!tokens.isEmpty()) {
            repository.deleteByTokenIn(tokens);
        }
    }
}
