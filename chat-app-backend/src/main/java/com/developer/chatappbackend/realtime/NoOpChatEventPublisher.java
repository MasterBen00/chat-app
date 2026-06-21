package com.developer.chatappbackend.realtime;

import com.developer.chatappbackend.message.dto.MessageResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Phase-2 fallback. Logs at debug and discards events. Phase 3's STOMP publisher
 * is annotated {@code @Primary} and takes precedence wherever it is on the classpath.
 */
@Slf4j
@Component
public class NoOpChatEventPublisher implements ChatEventPublisher {

    @Override
    public void messageSent(MessageResponse message) {
        log.debug("[noop] MESSAGE_SENT conv={} id={}", message.conversationId(), message.id());
    }

    @Override
    public void messageEdited(UUID conversationId, Long messageId, String content, Instant editedAt) {
        log.debug("[noop] MESSAGE_EDITED conv={} id={}", conversationId, messageId);
    }

    @Override
    public void messageDeleted(UUID conversationId, Long messageId, Instant deletedAt) {
        log.debug("[noop] MESSAGE_DELETED conv={} id={}", conversationId, messageId);
    }

    @Override
    public void messageRead(UUID conversationId, UUID userId, Long lastReadMessageId) {
        log.debug("[noop] MESSAGE_READ conv={} user={} upto={}", conversationId, userId, lastReadMessageId);
    }

    @Override
    public void messageDelivered(UUID conversationId, UUID userId, Long lastDeliveredMessageId) {
        log.debug("[noop] MESSAGE_DELIVERED conv={} user={} upto={}", conversationId, userId, lastDeliveredMessageId);
    }
}
