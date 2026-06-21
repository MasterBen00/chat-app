package com.developer.chatappbackend.security;

import com.developer.chatappbackend.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Signs and verifies short-lived HS256 access tokens. Refresh tokens are opaque
 * and handled separately by {@code RefreshTokenService} — they are never JWTs.
 */
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final String issuer;
    private final long accessTtlSeconds;

    public JwtTokenProvider(AppProperties props) {
        this.key = Keys.hmacShaKeyFor(props.jwt().secret().getBytes(StandardCharsets.UTF_8));
        this.issuer = props.jwt().issuer();
        this.accessTtlSeconds = props.jwt().accessTokenTtl().toSeconds();
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    public String generateAccessToken(UUID userId, String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(userId.toString())
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTtlSeconds)))
                .signWith(key)
                .compact();
    }

    /**
     * Verifies signature, issuer and expiry. Returns the principal, or null if the
     * token is missing/invalid/expired (callers treat null as "unauthenticated").
     */
    public AuthPrincipal parse(String token) {
        try {
            Jws<Claims> jws = Jwts.parser()
                    .requireIssuer(issuer)
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);
            Claims claims = jws.getPayload();
            return new AuthPrincipal(UUID.fromString(claims.getSubject()), claims.get("username", String.class));
        } catch (Exception ex) {
            return null;
        }
    }
}
