package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.conversation.entity.ConversationMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationMemberRepository
        extends JpaRepository<ConversationMember, ConversationMemberId> {

    Optional<ConversationMember> findByConversationIdAndUserId(UUID conversationId, UUID userId);

    boolean existsByConversationIdAndUserIdAndLeftAtIsNull(UUID conversationId, UUID userId);

    List<ConversationMember> findByConversationIdAndLeftAtIsNull(UUID conversationId);

    /** Active members across many conversations — used to batch-load list members (no N+1). */
    List<ConversationMember> findByConversationIdInAndLeftAtIsNull(Collection<UUID> conversationIds);

    long countByConversationIdAndLeftAtIsNull(UUID conversationId);
}
