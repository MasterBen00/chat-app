package com.developer.chatappbackend.security;

import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.exception.Exceptions.RateLimitException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

/**
 * Redis-backed fixed-window rate limiter — limits are shared across every app
 * instance (unlike a per-JVM bucket). Auth endpoints are limited per client IP;
 * message sends per authenticated user. Fails <em>open</em>: if Redis is briefly
 * unavailable, requests are allowed rather than the API hard-failing.
 */
@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate redis;
    private final int authPerMinute;
    private final int messagesPer10s;

    public RateLimitInterceptor(StringRedisTemplate redis, AppProperties props) {
        this.redis = redis;
        this.authPerMinute = props.rateLimit().authRequestsPerMinute();
        this.messagesPer10s = props.rateLimit().messageRequestsPer10s();
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        String uri = request.getRequestURI();
        boolean isAuth = uri.startsWith("/api/v1/auth/");
        long windowMs = isAuth ? Duration.ofMinutes(1).toMillis() : Duration.ofSeconds(10).toMillis();
        int limit = isAuth ? authPerMinute : messagesPer10s;
        String subject = isAuth ? "auth:" + clientIp(request) : "msg:" + principalKey(request);

        if (!allow(subject + ":" + uri, windowMs, limit)) {
            response.setHeader("Retry-After", String.valueOf(windowMs / 1000));
            throw new RateLimitException("Too many requests. Please slow down.");
        }
        return true;
    }

    private boolean allow(String subject, long windowMs, int limit) {
        // Fixed window: bucket key rolls over every windowMs; INCR is atomic in Redis.
        String key = "rl:" + subject + ":" + (System.currentTimeMillis() / windowMs);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, Duration.ofMillis(windowMs));
            }
            return count == null || count <= limit;
        } catch (Exception e) {
            log.warn("Rate limiter unavailable, failing open: {}", e.getMessage());
            return true;
        }
    }

    private String principalKey(HttpServletRequest request) {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal p) {
            return p.id().toString();
        }
        return clientIp(request);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
