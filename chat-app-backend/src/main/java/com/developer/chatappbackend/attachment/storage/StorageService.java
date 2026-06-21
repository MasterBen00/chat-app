package com.developer.chatappbackend.attachment.storage;

import org.springframework.core.io.Resource;

/**
 * Storage abstraction (hexagonal port). Implementations decide where bytes live;
 * callers only ever see opaque storage keys and public URLs.
 * <ul>
 *   <li>Phase 2/5: {@link LocalStorageService} (filesystem).</li>
 *   <li>Phase 7: {@code S3StorageService} (config flip, no caller changes).</li>
 * </ul>
 */
public interface StorageService {

    Stored store(byte[] content, String originalFilename, String contentType);

    Resource load(String storageKey);

    void delete(String storageKey);

    String publicUrl(String storageKey);

    record Stored(String storageKey) {}
}
