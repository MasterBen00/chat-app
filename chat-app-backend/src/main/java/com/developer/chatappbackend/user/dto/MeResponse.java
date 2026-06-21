package com.developer.chatappbackend.user.dto;

import java.time.Instant;
import java.util.UUID;

/** The authenticated user's own profile (includes email). */
public record MeResponse(
        UUID id,
        String email,
        String username,
        String displayName,
        String profilePicture,
        boolean emailVerified,
        Instant createdAt
) {}
