package com.developer.chatappbackend.conversation.dto;

import jakarta.validation.constraints.Size;

/** PATCH semantics: null fields are left unchanged. */
public record UpdateConversationRequest(
        @Size(min = 1, max = 120) String name,
        @Size(max = 500) String description
) {}
