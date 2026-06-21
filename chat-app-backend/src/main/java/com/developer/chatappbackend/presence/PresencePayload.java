package com.developer.chatappbackend.presence;

import java.time.Instant;
import java.util.UUID;

/** Payload for USER_ONLINE / USER_OFFLINE events on {@code /topic/presence}. */
public record PresencePayload(UUID userId, boolean online, Instant lastSeen) {}
