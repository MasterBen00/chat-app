package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.conversation.dto.AddMembersRequest;
import com.developer.chatappbackend.conversation.dto.ConversationResponse;
import com.developer.chatappbackend.conversation.dto.CreateDirectRequest;
import com.developer.chatappbackend.conversation.dto.CreateGroupRequest;
import com.developer.chatappbackend.conversation.dto.MarkReadRequest;
import com.developer.chatappbackend.conversation.dto.MuteRequest;
import com.developer.chatappbackend.conversation.dto.UpdateConversationRequest;
import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    @GetMapping
    public List<ConversationResponse> list(@CurrentUser AuthPrincipal principal,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return conversationService.list(principal.id(), page, size);
    }

    @PostMapping("/direct")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse createDirect(@CurrentUser AuthPrincipal principal,
                                             @Valid @RequestBody CreateDirectRequest request) {
        return conversationService.createDirect(principal.id(), request.userId());
    }

    @PostMapping("/group")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse createGroup(@CurrentUser AuthPrincipal principal,
                                            @Valid @RequestBody CreateGroupRequest request) {
        return conversationService.createGroup(principal.id(), request);
    }

    @GetMapping("/{id}")
    public ConversationResponse get(@CurrentUser AuthPrincipal principal, @PathVariable UUID id) {
        return conversationService.get(principal.id(), id);
    }

    @PatchMapping("/{id}")
    public ConversationResponse update(@CurrentUser AuthPrincipal principal, @PathVariable UUID id,
                                       @Valid @RequestBody UpdateConversationRequest request) {
        return conversationService.update(principal.id(), id, request);
    }

    @PostMapping("/{id}/avatar")
    public ConversationResponse updateAvatar(@CurrentUser AuthPrincipal principal, @PathVariable UUID id,
                                             @RequestPart("file") MultipartFile file) {
        return conversationService.updateAvatar(principal.id(), id, file);
    }

    @PostMapping("/{id}/members")
    public ConversationResponse addMembers(@CurrentUser AuthPrincipal principal, @PathVariable UUID id,
                                           @Valid @RequestBody AddMembersRequest request) {
        return conversationService.addMembers(principal.id(), id, request.userIds());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@CurrentUser AuthPrincipal principal,
                             @PathVariable UUID id, @PathVariable UUID userId) {
        conversationService.removeMember(principal.id(), id, userId);
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@CurrentUser AuthPrincipal principal, @PathVariable UUID id) {
        conversationService.leave(principal.id(), id);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@CurrentUser AuthPrincipal principal, @PathVariable UUID id,
                         @Valid @RequestBody MarkReadRequest request) {
        conversationService.markRead(principal.id(), id, request.messageId());
    }

    @PostMapping("/{id}/mute")
    public ConversationResponse setMuted(@CurrentUser AuthPrincipal principal, @PathVariable UUID id,
                                         @RequestBody MuteRequest request) {
        return conversationService.setMuted(principal.id(), id, request.muted());
    }
}
