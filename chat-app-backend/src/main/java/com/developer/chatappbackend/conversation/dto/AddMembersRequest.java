package com.developer.chatappbackend.conversation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AddMembersRequest(
        @NotEmpty @Size(max = 100) List<UUID> userIds
) {}
