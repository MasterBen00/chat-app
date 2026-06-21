package com.developer.chatappbackend.realtime;

import com.developer.chatappbackend.websocket.event.WsEvent;

/**
 * Single fan-out seam for all server→client real-time delivery. Every publisher
 * (messages, typing, presence, calls) goes through here.
 * <ul>
 *   <li>{@code app.ws.relay=local} (default): deliver to this instance's STOMP broker.</li>
 *   <li>{@code app.ws.relay=redis}: publish to Redis so every instance delivers to its own
 *       locally-connected subscribers — enabling horizontal scale-out with no API/UI change.</li>
 * </ul>
 */
public interface EventBroadcaster {

    void broadcast(String destination, WsEvent event);

    /** Targeted delivery to a single user's queue (e.g. call signaling). */
    void sendToUser(String userId, String destination, WsEvent event);
}
