package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.ForbiddenException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Central authorization for conversation access — the defense against IDOR and
 * unauthorized-conversation-access. Every conversation/message operation funnels
 * through here, so membership is verified server-side regardless of the path id.
 */
@Component
@RequiredArgsConstructor
public class ConversationAccessGuard {

    private final ConversationMemberRepository memberRepository;

    @Transactional(readOnly = true)
    public ConversationMember requireActiveMember(UUID conversationId, UUID userId) {
        return memberRepository.findByConversationIdAndUserId(conversationId, userId)
                .filter(ConversationMember::isActive)
                .orElseThrow(() -> new ForbiddenException(ErrorCode.CONVERSATION_ACCESS_DENIED,
                        "You are not a member of this conversation."));
    }

    @Transactional(readOnly = true)
    public ConversationMember requireAdminOrOwner(UUID conversationId, UUID userId) {
        ConversationMember member = requireActiveMember(conversationId, userId);
        if (!member.isAdminOrOwner()) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN,
                    "This action requires an admin or owner role.");
        }
        return member;
    }
}
