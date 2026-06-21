package com.developer.chatappbackend.websocket;

import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Authenticates the STOMP CONNECT frame using the same JWT as REST (sent in the
 * {@code Authorization} native header). On success the {@link StompPrincipal} is
 * bound to the session and propagates to every later frame from that session.
 * A missing/invalid token rejects the connection.
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            if (header == null || !header.startsWith(BEARER_PREFIX)) {
                throw new org.springframework.messaging.MessagingException("Missing bearer token on CONNECT.");
            }
            AuthPrincipal principal = tokenProvider.parse(header.substring(BEARER_PREFIX.length()));
            if (principal == null) {
                throw new org.springframework.messaging.MessagingException("Invalid or expired token on CONNECT.");
            }
            accessor.setUser(new StompPrincipal(principal.id(), principal.username()));
        }
        return message;
    }
}
