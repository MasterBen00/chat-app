package com.developer.chatappbackend.message.dto;

import java.util.List;

/**
 * Keyset page of messages, newest-first. {@code nextCursor} is the id to pass as
 * {@code before} to fetch the next (older) page; null when there are no more.
 */
public record MessagePageResponse(
        List<MessageResponse> items,
        Long nextCursor,
        boolean hasMore
) {}
