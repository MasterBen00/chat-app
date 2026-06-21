package com.developer.chatappbackend.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateGroupRequest(

        @NotBlank @Size(min = 1, max = 120)
        String name,

        @Size(max = 500)
        String description,

        @Size(max = 1000, message = "a group cannot be created with more than 1000 members at once")
        List<UUID> memberIds
) {}
