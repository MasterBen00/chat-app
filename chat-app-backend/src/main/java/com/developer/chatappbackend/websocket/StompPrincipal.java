package com.developer.chatappbackend.websocket;

import java.security.Principal;
import java.util.UUID;

/**
 * The authenticated identity bound to a STOMP session at CONNECT. Its
 * {@link #getName()} is the user id string, which is also the address used by
 * {@code convertAndSendToUser(userId, …)} for per-user queues.
 */
public record StompPrincipal(UUID userId, String username) implements Principal {

    @Override
    public String getName() {
        return userId.toString();
    }
}
