package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.conversation.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByDirectKey(String directKey);

    /**
     * Conversation list for a user: each conversation plus its latest message and
     * unread count, in one query. The LATERAL join fetches the newest message per
     * conversation using the {@code (conversation_id, id DESC)} index; the
     * correlated subquery counts unread messages above the read watermark. No N+1.
     */
    @Query(value = """
            SELECT c.id                         AS conversationId,
                   c.type                       AS type,
                   c.name                       AS name,
                   c.avatar                     AS avatar,
                   c.created_by                 AS createdBy,
                   lm.id                        AS lastMessageId,
                   lm.content                   AS lastMessageContent,
                   lm.sender_id                 AS lastMessageSenderId,
                   lm.message_type              AS lastMessageType,
                   lm.created_at                AS lastMessageCreatedAt,
                   cm.last_read_message_id      AS lastReadMessageId,
                   (SELECT count(*) FROM messages m
                     WHERE m.conversation_id = c.id
                       AND m.id > COALESCE(cm.last_read_message_id, 0)
                       AND m.sender_id <> :me
                       AND m.deleted_at IS NULL) AS unreadCount
            FROM conversation_members cm
            JOIN conversations c ON c.id = cm.conversation_id
            LEFT JOIN LATERAL (
                SELECT id, content, sender_id, message_type, created_at
                FROM messages m2
                WHERE m2.conversation_id = c.id AND m2.deleted_at IS NULL
                ORDER BY m2.id DESC
                LIMIT 1
            ) lm ON true
            WHERE cm.user_id = :me AND cm.left_at IS NULL
            ORDER BY lm.created_at DESC NULLS LAST
            LIMIT :size OFFSET :offset
            """, nativeQuery = true)
    List<ConversationSummaryView> findSummariesForUser(
            @Param("me") UUID me, @Param("size") int size, @Param("offset") long offset);
}
