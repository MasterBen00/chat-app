package com.developer.chatappbackend.auth;

import com.developer.chatappbackend.auth.dto.AuthResponse;
import com.developer.chatappbackend.auth.dto.LoginRequest;
import com.developer.chatappbackend.auth.dto.RegisterRequest;
import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.ConflictException;
import com.developer.chatappbackend.exception.Exceptions.UnauthorizedException;
import com.developer.chatappbackend.security.JwtTokenProvider;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import com.developer.chatappbackend.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final AccountService accountService;
    private final UserMapper userMapper;

    @Transactional
    public AuthResponse register(RegisterRequest req, String deviceInfo) {
        if (userRepository.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictException("Email is already registered.");
        }
        if (userRepository.existsByUsernameIgnoreCase(req.username())) {
            throw new ConflictException("Username is already taken.");
        }

        User user = new User();
        user.setId(Uuids.v7());
        user.setEmail(req.email());
        user.setUsername(req.username());
        user.setDisplayName(req.displayName());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        userRepository.save(user);
        accountService.sendVerification(user); // emails a verification link

        return issueTokens(user, deviceInfo);
    }

    @Transactional
    public AuthResponse login(LoginRequest req, String deviceInfo) {
        User user = req.identifier().contains("@")
                ? userRepository.findByEmailIgnoreCase(req.identifier()).orElse(null)
                : userRepository.findByUsernameIgnoreCase(req.identifier()).orElse(null);

        // Constant-ish work whether or not the user exists, to blunt enumeration.
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "Invalid credentials.");
        }
        return issueTokens(user, deviceInfo);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        RefreshTokenService.Rotated rotated = refreshTokenService.rotate(refreshToken);
        User user = userRepository.findById(rotated.userId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_TOKEN, "User no longer exists."));
        String access = tokenProvider.generateAccessToken(user.getId(), user.getUsername());
        return AuthResponse.bearer(access, rotated.rawToken(),
                tokenProvider.accessTtlSeconds(), userMapper.toResponse(user));
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private AuthResponse issueTokens(User user, String deviceInfo) {
        String access = tokenProvider.generateAccessToken(user.getId(), user.getUsername());
        RefreshTokenService.Issued refresh = refreshTokenService.issue(user.getId(), deviceInfo);
        return AuthResponse.bearer(access, refresh.rawToken(),
                tokenProvider.accessTtlSeconds(), userMapper.toResponse(user));
    }
}
