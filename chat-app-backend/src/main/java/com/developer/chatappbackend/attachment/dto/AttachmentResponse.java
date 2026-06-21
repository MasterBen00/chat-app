package com.developer.chatappbackend.attachment.dto;

import java.util.UUID;

public record AttachmentResponse(
        UUID id,
        String fileName,
        String contentType,
        long sizeBytes,
        Integer width,
        Integer height,
        String url,
        String thumbnailUrl
) {}
