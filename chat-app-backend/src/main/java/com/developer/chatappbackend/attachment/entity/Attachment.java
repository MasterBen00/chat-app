package com.developer.chatappbackend.attachment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * An uploaded file. Created first (owner-scoped, {@code messageId} null), then
 * bound to a message on send. This two-step flow lets the client upload while
 * composing and keeps the send payload small (just attachment ids).
 */
@Entity
@Table(name = "attachments")
@Getter
@Setter
@NoArgsConstructor
public class Attachment {

    @Id
    private UUID id;

    @Column(name = "message_id")
    private Long messageId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    /** Opaque key resolved by the StorageService; never a raw filesystem path. */
    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    private Integer width;

    private Integer height;

    @Column(name = "thumbnail_key")
    private String thumbnailKey;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
