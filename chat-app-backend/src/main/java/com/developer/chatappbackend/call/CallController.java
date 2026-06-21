package com.developer.chatappbackend.call;

import com.developer.chatappbackend.conversation.ConversationAccessGuard;
import com.developer.chatappbackend.realtime.EventBroadcaster;
import com.developer.chatappbackend.websocket.StompPrincipal;
import com.developer.chatappbackend.websocket.event.WsEvent;
import com.developer.chatappbackend.websocket.event.WsEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

/**
 * Stateless WebRTC signaling relay. Both endpoints must be members of the
 * conversation; the server stamps {@code from} and forwards the signal to the
 * target user's private queue. Media never touches the server (peer-to-peer).
 */
@Controller
@RequiredArgsConstructor
public class CallController {

    private static final String USER_CALL_QUEUE = "/queue/calls";

    private final ConversationAccessGuard accessGuard;
    private final EventBroadcaster broadcaster;
    private final CallService callService;

    @MessageMapping("/calls/{conversationId}/signal")
    public void signal(@DestinationVariable UUID conversationId, CallSignal signal, Principal principal) {
        UUID from = userId(principal);
        if (signal.to() == null) {
            throw new MessagingException("Call signal requires a target user.");
        }
        // Both parties must belong to the conversation (authorization).
        accessGuard.requireActiveMember(conversationId, from);
        accessGuard.requireActiveMember(conversationId, signal.to());

        // Record lifecycle + write CALL timeline entries on terminal events.
        callService.onSignal(from, conversationId, signal.callId(), signal.type(), signal.to(), signal.media());

        CallSignal relayed = new CallSignal(
                signal.callId(), signal.type(), signal.to(), signal.media(),
                signal.sdp(), signal.candidate(), from, conversationId);

        broadcaster.sendToUser(signal.to().toString(), USER_CALL_QUEUE,
                WsEvent.of(WsEventType.CALL_SIGNAL, conversationId, relayed));
    }

    private UUID userId(Principal principal) {
        if (principal instanceof StompPrincipal p) {
            return p.userId();
        }
        throw new MessagingException("Unauthenticated call signal.");
    }
}
