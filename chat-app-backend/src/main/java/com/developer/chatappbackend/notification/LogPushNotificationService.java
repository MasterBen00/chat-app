package com.developer.chatappbackend.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.UUID;

/** Default push adapter: logs the notification. Swap via {@code app.push.provider}. */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.push.provider", havingValue = "log", matchIfMissing = true)
public class LogPushNotificationService implements PushNotificationService {

    @Override
    public void sendToUser(UUID userId, PushPayload payload) {
        log.info("[push:log] -> {} | {}: {}", userId, payload.title(), payload.body());
    }
}
