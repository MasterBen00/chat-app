package com.developer.chatappbackend.attachment;

import com.developer.chatappbackend.attachment.dto.AttachmentResponse;
import com.developer.chatappbackend.attachment.entity.Attachment;
import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;

    /** Upload a file, returning an attachment id to reference in a subsequent send. */
    @PostMapping("/api/v1/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentResponse upload(@CurrentUser AuthPrincipal principal,
                                     @RequestPart("file") MultipartFile file) {
        return attachmentService.upload(principal.id(), file);
    }

    /**
     * Public, capability-style download by opaque storage key (unguessable UUIDv7).
     * Permitted without auth in {@code SecurityConfig} so {@code <img src>} works.
     */
    @GetMapping("/api/v1/files/{storageKey}")
    public ResponseEntity<Resource> download(@PathVariable String storageKey) {
        Attachment attachment = attachmentService.getByAnyKey(storageKey);
        Resource resource = attachmentService.loadResource(storageKey);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachmentService.contentTypeForKey(attachment, storageKey)))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + attachment.getFileName() + "\"")
                .body(resource);
    }
}
