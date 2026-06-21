package com.developer.chatappbackend.message.dto;

import com.developer.chatappbackend.message.MessageType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Content rules (TEXT requires content; IMAGE/FILE require attachments) are
 * enforced in the service so the error carries a precise domain message.
 */
public record SendMessageRequest(

        @NotNull UUID clientMessageId,

        @NotNull MessageType type,

        @Size(max = 8000) String content,

        Long replyToId,

        @Size(max = 10) List<UUID> attachmentIds
) {}
