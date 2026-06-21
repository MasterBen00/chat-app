package com.developer.chatappbackend.presence;

import com.developer.chatappbackend.realtime.EventBroadcaster;
import com.developer.chatappbackend.websocket.StompPrincipal;
import com.developer.chatappbackend.websocket.event.WsEvent;
import com.developer.chatappbackend.websocket.event.WsEventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

/**
 * Bridges STOMP session lifecycle to presence. Online/offline are broadcast on
 * {@code /topic/presence} only on the true transition (first session connects /
 * last session disconnects), so multi-tab users don't flap.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PresenceEventListener {

    private static final String PRESENCE_TOPIC = "/topic/presence";

    private final PresenceService presenceService;
    private final EventBroadcaster broadcaster;

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        UUID userId = userId(event.getUser());
        if (userId == null) {
            return;
        }
        if (presenceService.onConnect(userId, accessor.getSessionId())) {
            broadcast(WsEventType.USER_ONLINE, new PresencePayload(userId, true, null));
            log.debug("USER_ONLINE {}", userId);
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        UUID userId = userId(event.getUser());
        if (userId == null) {
            return;
        }
        if (presenceService.onDisconnect(userId, event.getSessionId())) {
            broadcast(WsEventType.USER_OFFLINE, new PresencePayload(userId, false, Instant.now()));
            log.debug("USER_OFFLINE {}", userId);
        }
    }

    private void broadcast(WsEventType type, PresencePayload payload) {
        broadcaster.broadcast(PRESENCE_TOPIC, WsEvent.of(type, null, payload));
    }

    private UUID userId(Principal principal) {
        return principal instanceof StompPrincipal p ? p.userId() : null;
    }
}
