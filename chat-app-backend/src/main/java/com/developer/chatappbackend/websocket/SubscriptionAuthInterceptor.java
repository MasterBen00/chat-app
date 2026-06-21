package com.developer.chatappbackend.websocket;

import com.developer.chatappbackend.conversation.ConversationAccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Authorizes SUBSCRIBE frames. A client may only subscribe to a conversation
 * topic it belongs to — the WebSocket analogue of the REST IDOR guard. Other
 * destinations (presence, per-user queues) require only an authenticated session.
 */
@Component
@RequiredArgsConstructor
public class SubscriptionAuthInterceptor implements ChannelInterceptor {

    private static final Pattern CONVERSATION_TOPIC =
            Pattern.compile("^/topic/conversations/([0-9a-fA-F-]{36})$");

    private final ConversationAccessGuard accessGuard;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }

        if (!(accessor.getUser() instanceof StompPrincipal principal)) {
            throw new MessagingException("Unauthenticated subscription.");
        }

        String destination = accessor.getDestination();
        if (destination == null) {
            throw new MessagingException("Subscription requires a destination.");
        }

        var matcher = CONVERSATION_TOPIC.matcher(destination);
        if (matcher.matches()) {
            UUID conversationId = UUID.fromString(matcher.group(1));
            // Throws ForbiddenException if the user is not an active member.
            accessGuard.requireActiveMember(conversationId, principal.userId());
        }
        return message;
    }
}
