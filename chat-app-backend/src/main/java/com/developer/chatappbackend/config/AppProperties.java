package com.developer.chatappbackend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Strongly-typed binding of the {@code app.*} configuration tree.
 * Centralising config here keeps magic strings out of the codebase and gives
 * compile-time safety over {@code @Value} injection.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Cors cors,
        Storage storage,
        RateLimit rateLimit,
        Webrtc webrtc,
        Web web
) {

    /** Public base URL of the SPA, used to build verification / reset links in emails. */
    public record Web(String baseUrl) {}


    /** STUN/TURN servers handed to the browser's RTCPeerConnection (Phase 8). */
    public record Webrtc(List<IceServer> iceServers) {
        public record IceServer(List<String> urls, String username, String credential) {}
    }


    public record Jwt(
            String secret,
            String issuer,
            Duration accessTokenTtl,
            Duration refreshTokenTtl
    ) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Storage(String backend, Local local, S3 s3) {
        public record Local(String basePath, String publicBaseUrl) {}

        /** S3 / S3-compatible (e.g. MinIO) settings; used when {@code backend=s3}. */
        public record S3(
                String bucket,
                String region,
                String endpoint,       // null for AWS; set for MinIO/other S3-compatible
                String accessKey,
                String secretKey,
                String publicBaseUrl   // base URL clients use to fetch objects
        ) {}
    }

    public record RateLimit(int authRequestsPerMinute, int messageRequestsPer10s) {}
}
