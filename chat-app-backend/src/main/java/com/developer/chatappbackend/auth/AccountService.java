package com.developer.chatappbackend.auth;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.email.EmailService;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import com.developer.chatappbackend.user.RefreshTokenRepository;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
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
 * Email verification + password reset/change. Tokens are opaque, single-use, and
 * stored hashed (raw value only travels in the emailed link). Forgot-password is
 * deliberately non-enumerating (always succeeds whether or not the email exists).
 */
@Service
@RequiredArgsConstructor
public class AccountService {

    private static final Duration VERIFY_TTL = Duration.ofHours(24);
    private static final Duration RESET_TTL = Duration.ofHours(1);

    private final AccountTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public void sendVerification(User user) {
        String raw = issue(user.getId(), AccountTokenType.VERIFY_EMAIL, VERIFY_TTL);
        emailService.sendEmailVerification(user.getEmail(), user.getDisplayName(),
                link("/verify-email", raw));
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountToken token = consume(rawToken, AccountTokenType.VERIFY_EMAIL);
        userRepository.findById(token.getUserId()).ifPresent(u -> u.setEmailVerified(true));
    }

    @Transactional
    public void resendVerification(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        if (!user.isEmailVerified()) {
            sendVerification(user);
        }
    }

    @Transactional
    public void requestPasswordReset(String email) {
        // No enumeration: behave identically whether or not the address exists.
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            String raw = issue(user.getId(), AccountTokenType.PASSWORD_RESET, RESET_TTL);
            emailService.sendPasswordReset(user.getEmail(), user.getDisplayName(),
                    link("/reset-password", raw));
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        AccountToken token = consume(rawToken, AccountTokenType.PASSWORD_RESET);
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new BadRequestException("Invalid token."));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        // Invalidate all existing sessions after a reset.
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
    }

    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    // ------------------------------------------------------------- internals

    private String issue(UUID userId, AccountTokenType type, Duration ttl) {
        String raw = randomToken();
        AccountToken token = new AccountToken();
        token.setId(Uuids.v7());
        token.setUserId(userId);
        token.setTokenHash(hash(raw));
        token.setType(type);
        token.setExpiresAt(Instant.now().plus(ttl));
        tokenRepository.save(token);
        return raw;
    }

    private AccountToken consume(String rawToken, AccountTokenType expectedType) {
        AccountToken token = tokenRepository.findByTokenHash(hash(rawToken))
                .filter(t -> t.getType() == expectedType)
                .filter(t -> t.isUsable(Instant.now()))
                .orElseThrow(() -> new BadRequestException("Invalid or expired token."));
        token.setUsedAt(Instant.now());
        return token;
    }

    private String link(String path, String rawToken) {
        return props.web().baseUrl() + path + "?token=" + rawToken;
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
