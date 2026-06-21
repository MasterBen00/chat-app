package com.developer.chatappbackend.attachment;

import com.developer.chatappbackend.attachment.dto.AttachmentResponse;
import com.developer.chatappbackend.attachment.entity.Attachment;
import com.developer.chatappbackend.attachment.storage.StorageService;
import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp",
            "application/pdf", "text/plain", "text/csv",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/zip"
    );

    private final AttachmentRepository attachmentRepository;
    private final StorageService storageService;

    @Transactional
    public AttachmentResponse upload(UUID ownerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BadRequestException("Unsupported file type: " + contentType);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BadRequestException("Could not read uploaded file.");
        }

        StorageService.Stored stored = storageService.store(bytes, file.getOriginalFilename(), contentType);

        Attachment attachment = new Attachment();
        attachment.setId(Uuids.v7());
        attachment.setOwnerId(ownerId);
        attachment.setStorageKey(stored.storageKey());
        attachment.setFileName(StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "file" : file.getOriginalFilename()));
        attachment.setContentType(contentType);
        attachment.setSizeBytes(file.getSize());
        if (contentType.startsWith("image/")) {
            generateThumbnail(bytes, contentType, attachment);
        }
        attachmentRepository.save(attachment);

        return toResponse(attachment);
    }

    /** Reads image dimensions and, for large non-GIF images, stores a JPEG thumbnail. */
    private void generateThumbnail(byte[] bytes, String contentType, Attachment attachment) {
        try {
            java.awt.image.BufferedImage img =
                    javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (img == null) {
                return; // unsupported codec (e.g. webp) — fall back to the original
            }
            int w = img.getWidth();
            int h = img.getHeight();
            attachment.setWidth(w);
            attachment.setHeight(h);

            int max = 480;
            if ("image/gif".equals(contentType) || Math.max(w, h) <= max) {
                return; // keep animated GIFs intact; small images need no thumbnail
            }
            double scale = (double) max / Math.max(w, h);
            int tw = Math.max(1, (int) Math.round(w * scale));
            int th = Math.max(1, (int) Math.round(h * scale));

            java.awt.image.BufferedImage thumb =
                    new java.awt.image.BufferedImage(tw, th, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = thumb.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, 0, 0, tw, th, java.awt.Color.WHITE, null);
            g.dispose();

            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(thumb, "jpeg", out);
            StorageService.Stored thumbStored = storageService.store(out.toByteArray(), "thumb.jpg", "image/jpeg");
            attachment.setThumbnailKey(thumbStored.storageKey());
        } catch (Exception e) {
            // Thumbnails are best-effort; never fail an upload over one.
        }
    }

    /** Validates ownership + availability, then binds the uploads to a message. */
    @Transactional
    public List<Attachment> bindToMessage(Long messageId, List<UUID> attachmentIds, UUID ownerId) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            return List.of();
        }
        List<Attachment> attachments =
                attachmentRepository.findByIdInAndOwnerIdAndMessageIdIsNull(attachmentIds, ownerId);
        if (attachments.size() != attachmentIds.size()) {
            throw new BadRequestException("One or more attachments are invalid, already used, or not yours.");
        }
        attachments.forEach(a -> a.setMessageId(messageId));
        attachmentRepository.saveAll(attachments);
        return attachments;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<Attachment>> loadForMessages(Collection<Long> messageIds) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }
        return attachmentRepository.findByMessageIdIn(messageIds).stream()
                .collect(Collectors.groupingBy(Attachment::getMessageId));
    }

    @Transactional(readOnly = true)
    public Attachment getByAnyKey(String storageKey) {
        return attachmentRepository.findByStorageKeyOrThumbnailKey(storageKey, storageKey)
                .orElseThrow(() -> new NotFoundException("File not found."));
    }

    /** Content type to serve a key with — thumbnails are always JPEG. */
    public String contentTypeForKey(Attachment attachment, String storageKey) {
        return storageKey.equals(attachment.getThumbnailKey()) ? "image/jpeg" : attachment.getContentType();
    }

    public Resource loadResource(String storageKey) {
        return storageService.load(storageKey);
    }

    public AttachmentResponse toResponse(Attachment a) {
        return new AttachmentResponse(
                a.getId(), a.getFileName(), a.getContentType(), a.getSizeBytes(),
                a.getWidth(), a.getHeight(),
                storageService.publicUrl(a.getStorageKey()),
                a.getThumbnailKey() == null ? null : storageService.publicUrl(a.getThumbnailKey()));
    }

    public List<AttachmentResponse> toResponses(List<Attachment> attachments) {
        return attachments.stream().map(this::toResponse).toList();
    }

    public Function<Attachment, AttachmentResponse> responseMapper() {
        return this::toResponse;
    }
}
