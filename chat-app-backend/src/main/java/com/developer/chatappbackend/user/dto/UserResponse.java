package com.developer.chatappbackend.user.dto;

import java.util.UUID;

/** Public-facing profile. Never exposes email or password hash. */
public record UserResponse(
        UUID id,
        String username,
        String displayName,
        String profilePicture
) {}
