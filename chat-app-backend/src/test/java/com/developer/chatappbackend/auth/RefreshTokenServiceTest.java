package com.developer.chatappbackend.auth;

import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.exception.ApiException;
import com.developer.chatappbackend.user.RefreshTokenRepository;
import com.developer.chatappbackend.user.entity.RefreshToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    RefreshTokenRepository repository;

    RefreshTokenService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(
                new AppProperties.Jwt("dev-secret-key-that-is-long-enough-0123456789", "chat-app",
                        Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Cors(List.of()),
                new AppProperties.Storage("local", new AppProperties.Storage.Local("p", "u"), null),
                new AppProperties.RateLimit(10, 20),
                new AppProperties.Webrtc(java.util.List.of()),
                new AppProperties.Web("http://localhost"));
        service = new RefreshTokenService(repository, props);
    }

    @Test
    void issueStoresHashedTokenAndReturnsRawOnce() {
        when(repository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        UUID userId = UUID.randomUUID();

        RefreshTokenService.Issued issued = service.issue(userId, "Firefox");

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertThat(issued.rawToken()).isNotBlank();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getTokenHash()).isNotBlank().isNotEqualTo(issued.rawToken()); // hashed, not raw
        assertThat(saved.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    void rotateRevokesPresentedTokenAndIssuesNew() {
        UUID userId = UUID.randomUUID();
        RefreshToken active = new RefreshToken();
        active.setId(UUID.randomUUID());
        active.setUserId(userId);
        active.setExpiresAt(Instant.now().plus(Duration.ofDays(1)));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(active));
        when(repository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RefreshTokenService.Rotated rotated = service.rotate("some-raw-token");

        assertThat(rotated.userId()).isEqualTo(userId);
        assertThat(active.getRevokedAt()).isNotNull(); // old token revoked
        verify(repository, times(2)).save(any(RefreshToken.class)); // revoke old + persist new
    }

    @Test
    void rotateOfRevokedTokenIsTreatedAsTheftAndBurnsFamily() {
        UUID userId = UUID.randomUUID();
        RefreshToken revoked = new RefreshToken();
        revoked.setUserId(userId);
        revoked.setExpiresAt(Instant.now().plus(Duration.ofDays(1)));
        revoked.setRevokedAt(Instant.now().minusSeconds(10));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> service.rotate("reused-token")).isInstanceOf(ApiException.class);

        verify(repository).revokeAllForUser(eq(userId), any(Instant.class));
        verify(repository, never()).save(any(RefreshToken.class));
    }
}
