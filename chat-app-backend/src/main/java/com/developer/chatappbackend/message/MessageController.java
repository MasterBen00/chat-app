package com.developer.chatappbackend.message;

import com.developer.chatappbackend.message.dto.EditMessageRequest;
import com.developer.chatappbackend.message.dto.MessagePageResponse;
import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.message.dto.SendMessageRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @GetMapping("/api/v1/conversations/{conversationId}/messages")
    public MessagePageResponse history(@CurrentUser AuthPrincipal principal,
                                       @PathVariable UUID conversationId,
                                       @RequestParam(required = false) Long before,
                                       @RequestParam(required = false) Integer limit) {
        return messageService.history(principal.id(), conversationId, before, limit);
    }

    @PostMapping("/api/v1/conversations/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@CurrentUser AuthPrincipal principal,
                                @PathVariable UUID conversationId,
                                @Valid @RequestBody SendMessageRequest request) {
        return messageService.send(principal.id(), conversationId, request);
    }

    @GetMapping("/api/v1/conversations/{conversationId}/messages/search")
    public MessagePageResponse search(@CurrentUser AuthPrincipal principal,
                                      @PathVariable UUID conversationId,
                                      @RequestParam("q") String query,
                                      @RequestParam(required = false) Long before,
                                      @RequestParam(required = false) Integer limit) {
        return messageService.search(principal.id(), conversationId, query, before, limit);
    }

    @GetMapping("/api/v1/messages/search")
    public MessagePageResponse searchAll(@CurrentUser AuthPrincipal principal,
                                         @RequestParam("q") String query,
                                         @RequestParam(required = false) Long before,
                                         @RequestParam(required = false) Integer limit) {
        return messageService.searchAll(principal.id(), query, before, limit);
    }

    @PatchMapping("/api/v1/messages/{messageId}")
    public MessageResponse edit(@CurrentUser AuthPrincipal principal,
                                @PathVariable Long messageId,
                                @Valid @RequestBody EditMessageRequest request) {
        return messageService.edit(principal.id(), messageId, request);
    }

    @DeleteMapping("/api/v1/messages/{messageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser AuthPrincipal principal, @PathVariable Long messageId) {
        messageService.delete(principal.id(), messageId);
    }
}
