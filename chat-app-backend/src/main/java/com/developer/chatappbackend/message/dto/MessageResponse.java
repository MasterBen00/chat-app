package com.developer.chatappbackend.message.dto;

import com.developer.chatappbackend.attachment.dto.AttachmentResponse;
import com.developer.chatappbackend.message.MessageType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
        Long id,
        UUID conversationId,
        UUID senderId,
        MessageType type,
        String content,
        Long replyToId,
        ReplyPreview replyTo,
        List<AttachmentResponse> attachments,
        Instant createdAt,
        Instant editedAt,
        Instant deletedAt
) {
    /** Lightweight preview of the replied-to message (no nested replies). */
    public record ReplyPreview(Long id, UUID senderId, String content, boolean deleted) {}
}
