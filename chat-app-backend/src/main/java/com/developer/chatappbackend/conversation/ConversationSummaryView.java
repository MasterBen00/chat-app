package com.developer.chatappbackend.conversation;

import java.time.Instant;
import java.util.UUID;

/**
 * Read projection for the conversation-list query. One row per conversation the
 * caller belongs to, including the last message and a pre-computed unread count,
 * all resolved in a single round trip (see {@code ConversationRepository}).
 */
public interface ConversationSummaryView {
    UUID getConversationId();
    String getType();
    String getName();
    String getAvatar();
    UUID getCreatedBy();

    Long getLastMessageId();
    String getLastMessageContent();
    UUID getLastMessageSenderId();
    String getLastMessageType();
    Instant getLastMessageCreatedAt();

    Long getLastReadMessageId();
    long getUnreadCount();
}
