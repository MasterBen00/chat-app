package com.developer.chatappbackend.websocket;

import com.developer.chatappbackend.conversation.ConversationAccessGuard;
import com.developer.chatappbackend.conversation.ConversationService;
import com.developer.chatappbackend.presence.TypingService;
import com.developer.chatappbackend.realtime.EventBroadcaster;
import com.developer.chatappbackend.websocket.event.WsEvent;
import com.developer.chatappbackend.websocket.event.WsEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;

/**
 * Inbound STOMP handlers for client→server frames sent to {@code /app/**}.
 * Typing is broadcast to the conversation topic and recorded in Redis (TTL);
 * read advances the watermark via the existing service, which fans out MESSAGE_READ.
 */
@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final TypingService typingService;
    private final ConversationService conversationService;
    private final ConversationAccessGuard accessGuard;
    private final EventBroadcaster broadcaster;

    public record TypingMessage(boolean typing) {}

    public record ReadMessage(Long messageId) {}

    public record DeliveredMessage(Long messageId) {}

    @MessageMapping("/conversations/{conversationId}/typing")
    public void typing(@DestinationVariable UUID conversationId, TypingMessage message, Principal principal) {
        UUID userId = userId(principal);
        accessGuard.requireActiveMember(conversationId, userId);

        WsEventType type;
        if (message.typing()) {
            typingService.start(conversationId, userId);
            type = WsEventType.TYPING_STARTED;
        } else {
            typingService.stop(conversationId, userId);
            type = WsEventType.TYPING_STOPPED;
        }
        broadcaster.broadcast("/topic/conversations/" + conversationId,
                WsEvent.of(type, conversationId, Map.of("userId", userId)));
    }

    @MessageMapping("/conversations/{conversationId}/read")
    public void read(@DestinationVariable UUID conversationId, ReadMessage message, Principal principal) {
        // markRead enforces membership and publishes MESSAGE_READ through ChatEventPublisher.
        conversationService.markRead(userId(principal), conversationId, message.messageId());
    }

    @MessageMapping("/conversations/{conversationId}/delivered")
    public void delivered(@DestinationVariable UUID conversationId, DeliveredMessage message, Principal principal) {
        conversationService.markDelivered(userId(principal), conversationId, message.messageId());
    }

    private UUID userId(Principal principal) {
        if (principal instanceof StompPrincipal p) {
            return p.userId();
        }
        throw new org.springframework.messaging.MessagingException("Unauthenticated WebSocket message.");
    }
}
