package com.developer.chatappbackend.notification;

import com.developer.chatappbackend.conversation.ConversationMemberRepository;
import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.notification.PushNotificationService.PushPayload;
import com.developer.chatappbackend.presence.PresenceService;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Decides who needs a push for a new message: every active member except the
 * sender who is currently <em>offline</em> (online users already get the live WS
 * event). Runs async so it never slows the send path.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final ConversationMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final PresenceService presenceService;
    private final PushNotificationService pushService;

    @Async
    public void onMessageSent(MessageResponse message) {
        String senderName = userRepository.findById(message.senderId())
                .map(User::getDisplayName).orElse("New message");
        String body = previewOf(message);

        memberRepository.findByConversationIdAndLeftAtIsNull(message.conversationId()).stream()
                .filter(m -> !m.getUserId().equals(message.senderId()))
                .filter(m -> !m.isMuted())            // respect per-conversation mute
                .map(m -> m.getUserId())
                .filter(uid -> !presenceService.isOnline(uid))
                .forEach(uid -> pushService.sendToUser(uid, new PushPayload(
                        senderName, body,
                        Map.of("conversationId", message.conversationId().toString(),
                                "messageId", String.valueOf(message.id())))));
    }

    private String previewOf(MessageResponse m) {
        return switch (m.type()) {
            case IMAGE -> "📷 Photo";
            case FILE -> "📎 Attachment";
            default -> m.content() == null ? "New message" : m.content();
        };
    }
}
