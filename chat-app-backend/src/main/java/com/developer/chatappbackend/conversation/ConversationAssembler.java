package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.conversation.dto.ConversationResponse;
import com.developer.chatappbackend.conversation.dto.MemberResponse;
import com.developer.chatappbackend.conversation.entity.Conversation;
import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.message.MessageType;
import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Builds {@link ConversationResponse} from entities + batch-loaded users (no N+1). */
@Component
@RequiredArgsConstructor
public class ConversationAssembler {

    private final UserRepository userRepository;

    public ConversationResponse toResponse(Conversation c, List<ConversationMember> members,
                                           MessageResponse lastMessage, long unreadCount, UUID viewerId) {
        Map<UUID, User> users = loadUsers(members.stream().map(ConversationMember::getUserId).toList());
        return build(c, members, users, lastMessage, unreadCount, viewerId);
    }

    public ConversationResponse build(Conversation c, List<ConversationMember> members,
                                      Map<UUID, User> users, MessageResponse lastMessage,
                                      long unreadCount, UUID viewerId) {
        List<MemberResponse> memberResponses = members.stream()
                .map(m -> toMemberResponse(m, users.get(m.getUserId())))
                .toList();
        boolean muted = members.stream()
                .filter(m -> m.getUserId().equals(viewerId))
                .findFirst().map(ConversationMember::isMuted).orElse(false);
        return new ConversationResponse(
                c.getId(), c.getType(), c.getName(), c.getDescription(), c.getAvatar(),
                c.getCreatedBy(), memberResponses, lastMessage, unreadCount, muted, c.getCreatedAt());
    }

    public MemberResponse toMemberResponse(ConversationMember m, User user) {
        return new MemberResponse(
                m.getUserId(),
                user != null ? user.getUsername() : null,
                user != null ? user.getDisplayName() : null,
                user != null ? user.getProfilePicture() : null,
                m.getRole());
    }

    public Map<UUID, User> loadUsers(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findByIdIn(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    /** Minimal last-message preview for the conversation list (no attachments/reply). */
    public MessageResponse previewFromSummary(ConversationSummaryView v) {
        if (v.getLastMessageId() == null) {
            return null;
        }
        return new MessageResponse(
                v.getLastMessageId(), v.getConversationId(), v.getLastMessageSenderId(),
                MessageType.valueOf(v.getLastMessageType()), v.getLastMessageContent(),
                null, null, List.of(), v.getLastMessageCreatedAt(), null, null);
    }
}
