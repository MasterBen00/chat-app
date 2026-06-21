package com.developer.chatappbackend.conversation.entity;

import com.developer.chatappbackend.conversation.MemberRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Membership row. Also carries the read/delivery <em>watermarks</em>
 * ({@code lastReadMessageId}, {@code lastDeliveredMessageId}) — this is how read
 * receipts and unread counts are computed without per-message read rows.
 */
@Entity
@Table(name = "conversation_members")
@IdClass(ConversationMemberId.class)
@Getter
@Setter
@NoArgsConstructor
public class ConversationMember {

    @Id
    @Column(name = "conversation_id")
    private UUID conversationId;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MemberRole role = MemberRole.MEMBER;

    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    @Column(name = "last_delivered_message_id")
    private Long lastDeliveredMessageId;

    @Column(nullable = false)
    private boolean muted = false;

    @CreationTimestamp
    @Column(name = "joined_at", updatable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    public boolean isActive() {
        return leftAt == null;
    }

    public boolean isAdminOrOwner() {
        return role == MemberRole.OWNER || role == MemberRole.ADMIN;
    }
}
