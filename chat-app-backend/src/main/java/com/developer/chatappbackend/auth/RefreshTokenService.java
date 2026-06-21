package com.developer.chatappbackend.auth;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.UnauthorizedException;
import com.developer.chatappbackend.user.RefreshTokenRepository;
import com.developer.chatappbackend.user.entity.RefreshToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Opaque, rotating refresh tokens. The raw value is returned to the client once
 * and stored only as a SHA-256 hash. On each refresh the presented token is
 * revoked and a new one issued. Presenting an already-revoked token is treated as
 * theft: the entire token family for that user is revoked.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    public record Issued(String rawToken) {}

    public record Rotated(UUID userId, String rawToken) {}

    @Transactional
    public Issued issue(UUID userId, String deviceInfo) {
        String raw = randomToken();
        RefreshToken entity = new RefreshToken();
        entity.setId(Uuids.v7());
        entity.setUserId(userId);
        entity.setTokenHash(hash(raw));
        entity.setDeviceInfo(deviceInfo);
        entity.setExpiresAt(Instant.now().plus(refreshTtl()));
        repository.save(entity);
        return new Issued(raw);
    }

    @Transactional
    public Rotated rotate(String rawToken) {
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Invalid refresh token."));

        Instant now = Instant.now();
        if (token.getRevokedAt() != null) {
            // Reuse of a revoked token => probable theft. Burn the whole family.
            log.warn("Refresh token reuse detected for user {}; revoking all tokens.", token.getUserId());
            repository.revokeAllForUser(token.getUserId(), now);
            throw new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Refresh token has been revoked.");
        }
        if (!token.isActive(now)) {
            throw new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Refresh token has expired.");
        }

        token.setRevokedAt(now);
        repository.save(token);

        Issued next = issue(token.getUserId(), token.getDeviceInfo());
        return new Rotated(token.getUserId(), next.rawToken());
    }

    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(t -> {
            if (t.getRevokedAt() == null) {
                t.setRevokedAt(Instant.now());
                repository.save(t);
            }
        });
    }

    private Duration refreshTtl() {
        return props.jwt().refreshTokenTtl();
    }

    private String randomToken() {
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    private String hash(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
