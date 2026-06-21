package com.developer.chatappbackend.conversation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MarkReadRequest(@NotNull @Positive Long messageId) {}
