package com.developer.chatappbackend.security;

import java.util.UUID;

/**
 * The authenticated identity placed in the SecurityContext by
 * {@link JwtAuthenticationFilter}. Controllers receive it via {@code @CurrentUser}.
 */
public record AuthPrincipal(UUID id, String username) {
}
