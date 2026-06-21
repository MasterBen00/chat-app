package com.developer.chatappbackend.conversation.dto;

import com.developer.chatappbackend.conversation.ConversationType;
import com.developer.chatappbackend.message.dto.MessageResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        ConversationType type,
        String name,
        String description,
        String avatar,
        UUID createdBy,
        List<MemberResponse> members,
        MessageResponse lastMessage,
        long unreadCount,
        boolean muted,
        Instant createdAt
) {}
