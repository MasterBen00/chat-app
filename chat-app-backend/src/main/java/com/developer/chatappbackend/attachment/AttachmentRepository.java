package com.developer.chatappbackend.attachment;

import com.developer.chatappbackend.attachment.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    /** Caller-owned, not-yet-attached uploads — validated before binding to a message. */
    List<Attachment> findByIdInAndOwnerIdAndMessageIdIsNull(Collection<UUID> ids, UUID ownerId);

    Optional<Attachment> findByStorageKey(String storageKey);

    /** Resolves either the full-size key or a thumbnail key to its owning attachment. */
    Optional<Attachment> findByStorageKeyOrThumbnailKey(String storageKey, String thumbnailKey);

    /** Batch-load attachments for a page of messages (no N+1). */
    List<Attachment> findByMessageIdIn(Collection<Long> messageIds);
}
