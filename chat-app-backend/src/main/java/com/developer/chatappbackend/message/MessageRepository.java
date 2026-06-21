package com.developer.chatappbackend.message;

import com.developer.chatappbackend.message.entity.Message;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, Long> {

    // --- Keyset pagination (newest-first). Uses ix_messages_conv_id_desc. ---

    List<Message> findByConversationIdOrderByIdDesc(UUID conversationId, Limit limit);

    List<Message> findByConversationIdAndIdLessThanOrderByIdDesc(UUID conversationId, Long before, Limit limit);

    // --- Idempotent send ---

    Optional<Message> findByConversationIdAndClientMessageId(UUID conversationId, UUID clientMessageId);

    // --- Reply previews (batch) ---

    List<Message> findByIdIn(Collection<Long> ids);

    // --- Unread count above the read watermark (index-only count) ---

    @Query("""
            select count(m) from Message m
            where m.conversationId = :cid
              and m.id > :after
              and m.senderId <> :me
              and m.deletedAt is null
            """)
    long countUnread(@Param("cid") UUID conversationId, @Param("after") long after, @Param("me") UUID me);

    // --- Full-text search within a conversation (uses the GIN tsvector index) ---

    @Query(value = """
            SELECT * FROM messages m
            WHERE m.conversation_id = :cid
              AND m.deleted_at IS NULL
              AND to_tsvector('simple', m.content) @@ plainto_tsquery('simple', :q)
              AND (:before IS NULL OR m.id < :before)
            ORDER BY m.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Message> search(@Param("cid") UUID conversationId,
                         @Param("q") String query,
                         @Param("before") Long before,
                         @Param("limit") int limit);

    /** Full-text search across all conversations the user is an active member of. */
    @Query(value = """
            SELECT m.* FROM messages m
            JOIN conversation_members cm ON cm.conversation_id = m.conversation_id
                 AND cm.user_id = :me AND cm.left_at IS NULL
            WHERE m.deleted_at IS NULL
              AND to_tsvector('simple', m.content) @@ plainto_tsquery('simple', :q)
              AND (:before IS NULL OR m.id < :before)
            ORDER BY m.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Message> searchAll(@Param("me") UUID me,
                            @Param("q") String query,
                            @Param("before") Long before,
                            @Param("limit") int limit);
}
