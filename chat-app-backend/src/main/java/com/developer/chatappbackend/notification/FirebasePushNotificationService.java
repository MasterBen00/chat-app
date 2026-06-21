package com.developer.chatappbackend.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Firebase Cloud Messaging adapter (active when {@code app.push.provider=firebase}).
 * Resolves the user's registered device tokens, sends a multicast notification, and
 * prunes tokens FCM reports as unregistered/invalid. Requires application-default
 * credentials (env {@code GOOGLE_APPLICATION_CREDENTIALS} pointing at a service account).
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.push.provider", havingValue = "firebase")
@RequiredArgsConstructor
public class FirebasePushNotificationService implements PushNotificationService {

    private final DeviceTokenService deviceTokenService;

    @PostConstruct
    void init() {
        try {
            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(FirebaseOptions.builder()
                        .setCredentials(GoogleCredentials.getApplicationDefault())
                        .build());
                log.info("Firebase initialised for push notifications");
            }
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Firebase credentials not found (set GOOGLE_APPLICATION_CREDENTIALS) "
                            + "or set app.push.provider=log", e);
        }
    }

    @Override
    public void sendToUser(UUID userId, PushPayload payload) {
        List<String> tokens = deviceTokenService.tokensFor(userId);
        if (tokens.isEmpty()) {
            return;
        }
        MulticastMessage message = MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder()
                        .setTitle(payload.title())
                        .setBody(payload.body())
                        .build())
                .putAllData(payload.data())
                .build();
        try {
            BatchResponse response = FirebaseMessaging.getInstance().sendEachForMulticast(message);
            pruneInvalidTokens(tokens, response);
        } catch (Exception e) {
            log.warn("FCM send to {} failed: {}", userId, e.getMessage());
        }
    }

    private void pruneInvalidTokens(List<String> tokens, BatchResponse response) {
        List<String> dead = new ArrayList<>();
        List<SendResponse> responses = response.getResponses();
        for (int i = 0; i < responses.size(); i++) {
            SendResponse r = responses.get(i);
            if (!r.isSuccessful() && r.getException() != null) {
                MessagingErrorCode code = r.getException().getMessagingErrorCode();
                if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.INVALID_ARGUMENT) {
                    dead.add(tokens.get(i));
                }
            }
        }
        deviceTokenService.prune(dead);
    }
}
