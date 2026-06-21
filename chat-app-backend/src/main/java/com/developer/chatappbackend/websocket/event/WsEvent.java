package com.developer.chatappbackend.websocket.event;

import java.time.Instant;
import java.util.UUID;

/**
 * The single envelope every server→client real-time message uses, so the
 * frontend can route on {@code event} with one dispatcher.
 *
 * <pre>
 * { "event": "MESSAGE_SENT", "conversationId": "0190…", "timestamp": "…", "payload": { … } }
 * </pre>
 */
public record WsEvent(
        WsEventType event,
        UUID conversationId,
        Instant timestamp,
        Object payload
) {
    public static WsEvent of(WsEventType event, UUID conversationId, Object payload) {
        return new WsEvent(event, conversationId, Instant.now(), payload);
    }
}
