package com.developer.chatappbackend.websocket;

import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.realtime.ChatEventPublisher;
import com.developer.chatappbackend.realtime.EventBroadcaster;
import com.developer.chatappbackend.websocket.event.WsEvent;
import com.developer.chatappbackend.websocket.event.WsEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * The live realtime fan-out — replaces the Phase-2 no-op via {@code @Primary}.
 * Delivery goes through {@link EventBroadcaster}, so the same code path works for
 * a single instance or a Redis-relayed cluster. Subscribers were authorized at
 * SUBSCRIBE time, so topic membership is already guaranteed.
 */
@Primary
@Component
@RequiredArgsConstructor
public class StompChatEventPublisher implements ChatEventPublisher {

    private final EventBroadcaster broadcaster;

    @Override
    public void messageSent(MessageResponse message) {
        send(message.conversationId(), WsEventType.MESSAGE_SENT, message);
    }

    @Override
    public void messageEdited(UUID conversationId, Long messageId, String content, Instant editedAt) {
        send(conversationId, WsEventType.MESSAGE_EDITED,
                Map.of("id", messageId, "content", content, "editedAt", editedAt));
    }

    @Override
    public void messageDeleted(UUID conversationId, Long messageId, Instant deletedAt) {
        send(conversationId, WsEventType.MESSAGE_DELETED,
                Map.of("id", messageId, "deletedAt", deletedAt));
    }

    @Override
    public void messageRead(UUID conversationId, UUID userId, Long lastReadMessageId) {
        send(conversationId, WsEventType.MESSAGE_READ,
                Map.of("userId", userId, "lastReadMessageId", lastReadMessageId));
    }

    @Override
    public void messageDelivered(UUID conversationId, UUID userId, Long lastDeliveredMessageId) {
        send(conversationId, WsEventType.MESSAGE_DELIVERED,
                Map.of("userId", userId, "lastDeliveredMessageId", lastDeliveredMessageId));
    }

    private void send(UUID conversationId, WsEventType type, Object payload) {
        broadcaster.broadcast(
                "/topic/conversations/" + conversationId,
                WsEvent.of(type, conversationId, payload));
    }
}
