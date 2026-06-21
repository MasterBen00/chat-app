package com.developer.chatappbackend.realtime;

import com.developer.chatappbackend.websocket.event.WsEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Single-instance broadcaster: delivers straight to this node's STOMP broker.
 * The default when no Redis relay is configured.
 */
@Component
@ConditionalOnProperty(name = "app.ws.relay", havingValue = "local", matchIfMissing = true)
@RequiredArgsConstructor
public class LocalEventBroadcaster implements EventBroadcaster {

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public void broadcast(String destination, WsEvent event) {
        messagingTemplate.convertAndSend(destination, event);
    }

    @Override
    public void sendToUser(String userId, String destination, WsEvent event) {
        messagingTemplate.convertAndSendToUser(userId, destination, event);
    }
}
