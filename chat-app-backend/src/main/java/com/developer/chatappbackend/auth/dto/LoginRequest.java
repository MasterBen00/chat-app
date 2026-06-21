package com.developer.chatappbackend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code identifier} accepts either an email or a username. */
public record LoginRequest(
        @NotBlank String identifier,
        @NotBlank String password
) {}
