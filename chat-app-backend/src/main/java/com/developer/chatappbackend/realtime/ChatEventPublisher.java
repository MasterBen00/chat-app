package com.developer.chatappbackend.realtime;

import com.developer.chatappbackend.message.dto.MessageResponse;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbound real-time fan-out port. Services depend on this interface only and
 * never on STOMP/WebSocket types — keeping the transport swappable. Phase 2 ships
 * a no-op implementation; Phase 3 provides the STOMP-backed {@code @Primary} bean,
 * and Phase 7 replaces that with a Redis relay. No service code changes.
 */
public interface ChatEventPublisher {

    void messageSent(MessageResponse message);

    void messageEdited(UUID conversationId, Long messageId, String content, Instant editedAt);

    void messageDeleted(UUID conversationId, Long messageId, Instant deletedAt);

    void messageRead(UUID conversationId, UUID userId, Long lastReadMessageId);

    void messageDelivered(UUID conversationId, UUID userId, Long lastDeliveredMessageId);
}
