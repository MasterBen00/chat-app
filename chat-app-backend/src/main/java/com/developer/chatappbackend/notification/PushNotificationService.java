package com.developer.chatappbackend.notification;

import java.util.Map;
import java.util.UUID;

/**
 * Outbound push-notification port. Implementations decide the transport (FCM,
 * APNs, web-push). The default logs; a Firebase adapter is the production swap —
 * callers never change. This is the "design interfaces for future Firebase
 * integration" deliverable, now wired to fire on messages to offline recipients.
 */
public interface PushNotificationService {

    void sendToUser(UUID userId, PushPayload payload);

    record PushPayload(String title, String body, Map<String, String> data) {}
}
