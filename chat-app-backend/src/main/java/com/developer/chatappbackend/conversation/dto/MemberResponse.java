package com.developer.chatappbackend.conversation.dto;

import com.developer.chatappbackend.conversation.MemberRole;

import java.util.UUID;

public record MemberResponse(
        UUID userId,
        String username,
        String displayName,
        String profilePicture,
        MemberRole role
) {}
