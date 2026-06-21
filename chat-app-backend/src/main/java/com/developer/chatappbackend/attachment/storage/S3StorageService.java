package com.developer.chatappbackend.attachment.storage;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.config.AppProperties;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;

/**
 * S3 / S3-compatible storage adapter (the Phase-7 swap for {@link LocalStorageService}).
 * Activated by {@code app.storage.backend=s3}. Works with AWS S3 or any S3-compatible
 * service (e.g. MinIO) via an {@code endpoint} override + path-style addressing.
 * Callers are unchanged — they still see opaque keys and {@code publicUrl(key)}.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.backend", havingValue = "s3")
public class S3StorageService implements StorageService {

    private final S3Client client;
    private final String bucket;
    private final String publicBaseUrl;

    public S3StorageService(AppProperties props) {
        AppProperties.Storage.S3 cfg = props.storage().s3();
        if (cfg == null || !StringUtils.hasText(cfg.bucket())) {
            throw new IllegalStateException("app.storage.s3.bucket must be set when backend=s3");
        }
        this.bucket = cfg.bucket();
        this.publicBaseUrl = cfg.publicBaseUrl();

        var builder = S3Client.builder()
                .region(Region.of(cfg.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(cfg.accessKey(), cfg.secretKey())));
        if (StringUtils.hasText(cfg.endpoint())) {
            builder.endpointOverride(URI.create(cfg.endpoint()))
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        }
        this.client = builder.build();
        log.info("S3 storage initialised (bucket={})", bucket);
    }

    @Override
    public Stored store(byte[] content, String originalFilename, String contentType) {
        String key = Uuids.v7() + extensionOf(originalFilename);
        client.putObject(
                PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                RequestBody.fromBytes(content));
        return new Stored(key);
    }

    @Override
    public Resource load(String storageKey) {
        guardKey(storageKey);
        try {
            ResponseBytes<GetObjectResponse> bytes = client.getObjectAsBytes(
                    GetObjectRequest.builder().bucket(bucket).key(storageKey).build());
            return new ByteArrayResource(bytes.asByteArray());
        } catch (NoSuchKeyException e) {
            throw new NotFoundException("File not found.");
        }
    }

    @Override
    public void delete(String storageKey) {
        guardKey(storageKey);
        client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(storageKey).build());
    }

    @Override
    public String publicUrl(String storageKey) {
        return publicBaseUrl + "/" + storageKey;
    }

    @PreDestroy
    void close() {
        client.close();
    }

    private void guardKey(String key) {
        if (key.contains("/") || key.contains("\\") || key.contains("..")) {
            throw new BadRequestException("Invalid storage key.");
        }
    }

    private String extensionOf(String filename) {
        String ext = StringUtils.getFilenameExtension(filename);
        return (ext == null || ext.isBlank()) ? "" : "." + ext.toLowerCase();
    }
}
