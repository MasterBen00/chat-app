package com.developer.chatappbackend.attachment.storage;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Filesystem-backed storage. The storage key is a UUIDv7 plus the original
 * extension, so files are non-enumerable yet keep a usable content type on read.
 * Keys never contain path separators — guarding against path traversal.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.backend", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path basePath;
    private final String publicBaseUrl;

    public LocalStorageService(AppProperties props) {
        this.basePath = Path.of(props.storage().local().basePath()).toAbsolutePath().normalize();
        this.publicBaseUrl = props.storage().local().publicBaseUrl();
    }

    @PostConstruct
    void init() {
        try {
            Files.createDirectories(basePath);
            log.info("Local storage initialised at {}", basePath);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create storage directory: " + basePath, e);
        }
    }

    @Override
    public Stored store(byte[] content, String originalFilename, String contentType) {
        String ext = extensionOf(originalFilename);
        String key = Uuids.v7() + ext;
        Path target = resolveKey(key);
        try {
            Files.write(target, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store file", e);
        }
        return new Stored(key);
    }

    @Override
    public Resource load(String storageKey) {
        return new FileSystemResource(resolveKey(storageKey));
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolveKey(storageKey));
        } catch (IOException e) {
            log.warn("Failed to delete {}: {}", storageKey, e.getMessage());
        }
    }

    @Override
    public String publicUrl(String storageKey) {
        return publicBaseUrl + "/" + storageKey;
    }

    private Path resolveKey(String storageKey) {
        if (storageKey.contains("/") || storageKey.contains("\\") || storageKey.contains("..")) {
            throw new BadRequestException("Invalid storage key.");
        }
        return basePath.resolve(storageKey).normalize();
    }

    private String extensionOf(String filename) {
        String ext = StringUtils.getFilenameExtension(filename);
        return (ext == null || ext.isBlank()) ? "" : "." + ext.toLowerCase();
    }
}
