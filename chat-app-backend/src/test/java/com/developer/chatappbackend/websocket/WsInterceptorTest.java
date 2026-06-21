package com.developer.chatappbackend.websocket;

import com.developer.chatappbackend.conversation.ConversationAccessGuard;
import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.ForbiddenException;
import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Deterministic coverage of WebSocket CONNECT auth + SUBSCRIBE authorization. */
@ExtendWith(MockitoExtension.class)
class WsInterceptorTest {

    @Mock MessageChannel channel;
    @Mock JwtTokenProvider tokenProvider;
    @Mock ConversationAccessGuard accessGuard;

    private Message<byte[]> frame(StompCommand command, java.util.function.Consumer<StompHeaderAccessor> setup) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        setup.accept(accessor);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    // ---- CONNECT authentication ----

    @Test
    void connectWithoutTokenIsRejected() {
        var interceptor = new StompAuthChannelInterceptor(tokenProvider);
        Message<byte[]> connect = frame(StompCommand.CONNECT, a -> { });
        assertThatThrownBy(() -> interceptor.preSend(connect, channel))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void connectWithInvalidTokenIsRejected() {
        when(tokenProvider.parse("bad")).thenReturn(null);
        var interceptor = new StompAuthChannelInterceptor(tokenProvider);
        Message<byte[]> connect = frame(StompCommand.CONNECT,
                a -> a.setNativeHeader("Authorization", "Bearer bad"));
        assertThatThrownBy(() -> interceptor.preSend(connect, channel))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void connectWithValidTokenBindsPrincipal() {
        UUID uid = UUID.randomUUID();
        when(tokenProvider.parse("good")).thenReturn(new AuthPrincipal(uid, "alice"));
        var interceptor = new StompAuthChannelInterceptor(tokenProvider);
        Message<byte[]> connect = frame(StompCommand.CONNECT,
                a -> a.setNativeHeader("Authorization", "Bearer good"));

        Message<?> result = interceptor.preSend(connect, channel);
        StompHeaderAccessor out = StompHeaderAccessor.wrap(result);
        assertThat(out.getUser()).isInstanceOf(StompPrincipal.class);
        assertThat(((StompPrincipal) out.getUser()).userId()).isEqualTo(uid);
    }

    // ---- SUBSCRIBE authorization ----

    @Test
    void subscribeToConversationYouDoNotBelongToIsDenied() {
        UUID uid = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        when(accessGuard.requireActiveMember(eq(convId), eq(uid)))
                .thenThrow(new ForbiddenException(ErrorCode.CONVERSATION_ACCESS_DENIED, "nope"));
        var interceptor = new SubscriptionAuthInterceptor(accessGuard);
        Message<byte[]> sub = frame(StompCommand.SUBSCRIBE, a -> {
            a.setDestination("/topic/conversations/" + convId);
            a.setUser(new StompPrincipal(uid, "bob"));
        });
        assertThatThrownBy(() -> interceptor.preSend(sub, channel))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void subscribeAsMemberIsAllowed() {
        UUID uid = UUID.randomUUID();
        UUID convId = UUID.randomUUID();
        when(accessGuard.requireActiveMember(any(), any())).thenReturn(new ConversationMember());
        var interceptor = new SubscriptionAuthInterceptor(accessGuard);
        Message<byte[]> sub = frame(StompCommand.SUBSCRIBE, a -> {
            a.setDestination("/topic/conversations/" + convId);
            a.setUser(new StompPrincipal(uid, "alice"));
        });
        assertThat(interceptor.preSend(sub, channel)).isNotNull();
    }

    @Test
    void subscribeToPresenceNeedsNoMembership() {
        var interceptor = new SubscriptionAuthInterceptor(accessGuard);
        Message<byte[]> sub = frame(StompCommand.SUBSCRIBE, a -> {
            a.setDestination("/topic/presence");
            a.setUser(new StompPrincipal(UUID.randomUUID(), "alice"));
        });
        assertThat(interceptor.preSend(sub, channel)).isNotNull(); // guard never consulted
    }
}
