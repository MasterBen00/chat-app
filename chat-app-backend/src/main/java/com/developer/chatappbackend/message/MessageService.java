package com.developer.chatappbackend.message;

import com.developer.chatappbackend.attachment.AttachmentService;
import com.developer.chatappbackend.attachment.entity.Attachment;
import com.developer.chatappbackend.conversation.ConversationAccessGuard;
import com.developer.chatappbackend.conversation.ConversationMemberRepository;
import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.ForbiddenException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import com.developer.chatappbackend.message.dto.EditMessageRequest;
import com.developer.chatappbackend.message.dto.MessagePageResponse;
import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.message.dto.SendMessageRequest;
import com.developer.chatappbackend.message.entity.Message;
import com.developer.chatappbackend.notification.NotificationDispatcher;
import com.developer.chatappbackend.realtime.ChatEventPublisher;
import com.developer.chatappbackend.user.BlockService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MessageService {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;

    private final MessageRepository messageRepository;
    private final ConversationMemberRepository memberRepository;
    private final ConversationAccessGuard accessGuard;
    private final AttachmentService attachmentService;
    private final BlockService blockService;
    private final MessageAssembler assembler;
    private final ChatEventPublisher eventPublisher;
    private final NotificationDispatcher notificationDispatcher;
    private final MeterRegistry meterRegistry;

    // ------------------------------------------------------------------- send

    @Transactional
    public MessageResponse send(UUID me, UUID conversationId, SendMessageRequest req) {
        accessGuard.requireActiveMember(conversationId, me);

        if (req.type() == MessageType.SYSTEM) {
            throw new BadRequestException("SYSTEM messages cannot be sent by clients.");
        }
        guardNotBlockedDirect(conversationId, me);

        // Idempotency: a retried send with the same clientMessageId returns the original.
        var existing = messageRepository.findByConversationIdAndClientMessageId(conversationId, req.clientMessageId());
        if (existing.isPresent()) {
            return buildSingle(existing.get());
        }

        validateContent(req);
        validateReply(conversationId, req.replyToId());

        Message message = new Message();
        message.setConversationId(conversationId);
        message.setSenderId(me);
        message.setMessageType(req.type());
        message.setContent(StringUtils.hasText(req.content()) ? req.content() : null);
        message.setClientMessageId(req.clientMessageId());
        message.setReplyToId(req.replyToId());
        messageRepository.save(message); // assigns identity id

        List<Attachment> attachments =
                attachmentService.bindToMessage(message.getId(), req.attachmentIds(), me);

        // Sender has implicitly read their own message.
        memberRepository.findByConversationIdAndUserId(conversationId, me)
                .ifPresent(m -> m.setLastReadMessageId(message.getId()));

        MessageResponse response = assembler.toResponse(message, attachments, resolveReply(req.replyToId()));
        eventPublisher.messageSent(response);
        notificationDispatcher.onMessageSent(response); // async push to offline members
        meterRegistry.counter("chat.messages.sent", "type", req.type().name()).increment();
        return response;
    }

    // ------------------------------------------------------------------- edit

    @Transactional
    public MessageResponse edit(UUID me, Long messageId, EditMessageRequest req) {
        Message message = requireMessage(messageId);
        requireSender(message, me);
        if (message.isDeleted()) {
            throw new BadRequestException("Cannot edit a deleted message.");
        }
        if (message.getMessageType() != MessageType.TEXT) {
            throw new BadRequestException("Only text messages can be edited.");
        }
        message.setContent(req.content());
        message.setEditedAt(Instant.now());

        eventPublisher.messageEdited(message.getConversationId(), message.getId(),
                message.getContent(), message.getEditedAt());
        return buildSingle(message);
    }

    // ----------------------------------------------------------------- delete

    @Transactional
    public void delete(UUID me, Long messageId) {
        Message message = requireMessage(messageId);
        requireSender(message, me);
        if (message.isDeleted()) {
            return;
        }
        message.setDeletedAt(Instant.now());
        eventPublisher.messageDeleted(message.getConversationId(), message.getId(), message.getDeletedAt());
    }

    // ---------------------------------------------------------------- history

    @Transactional(readOnly = true)
    public MessagePageResponse history(UUID me, UUID conversationId, Long before, Integer limit) {
        accessGuard.requireActiveMember(conversationId, me);
        int size = clampLimit(limit);

        // Fetch one extra row to determine whether more pages exist.
        Limit fetch = Limit.of(size + 1);
        List<Message> rows = (before == null)
                ? messageRepository.findByConversationIdOrderByIdDesc(conversationId, fetch)
                : messageRepository.findByConversationIdAndIdLessThanOrderByIdDesc(conversationId, before, fetch);

        boolean hasMore = rows.size() > size;
        List<Message> page = hasMore ? new ArrayList<>(rows.subList(0, size)) : rows;
        Long nextCursor = (hasMore && !page.isEmpty()) ? page.get(page.size() - 1).getId() : null;

        return new MessagePageResponse(assembler.toPage(page), nextCursor, hasMore);
    }

    // ----------------------------------------------------------------- search

    @Transactional(readOnly = true)
    public MessagePageResponse search(UUID me, UUID conversationId, String query, Long before, Integer limit) {
        accessGuard.requireActiveMember(conversationId, me);
        if (!StringUtils.hasText(query) || query.trim().length() < 2) {
            throw new BadRequestException("Search query must be at least 2 characters.");
        }
        int size = clampLimit(limit);
        List<Message> rows = messageRepository.search(conversationId, query.trim(), before, size + 1);

        boolean hasMore = rows.size() > size;
        List<Message> page = hasMore ? new ArrayList<>(rows.subList(0, size)) : rows;
        Long nextCursor = (hasMore && !page.isEmpty()) ? page.get(page.size() - 1).getId() : null;

        return new MessagePageResponse(assembler.toPage(page), nextCursor, hasMore);
    }

    @Transactional(readOnly = true)
    public MessagePageResponse searchAll(UUID me, String query, Long before, Integer limit) {
        if (!StringUtils.hasText(query) || query.trim().length() < 2) {
            throw new BadRequestException("Search query must be at least 2 characters.");
        }
        int size = clampLimit(limit);
        List<Message> rows = messageRepository.searchAll(me, query.trim(), before, size + 1);
        boolean hasMore = rows.size() > size;
        List<Message> page = hasMore ? new ArrayList<>(rows.subList(0, size)) : rows;
        Long nextCursor = (hasMore && !page.isEmpty()) ? page.get(page.size() - 1).getId() : null;
        return new MessagePageResponse(assembler.toPage(page), nextCursor, hasMore);
    }

    // ------------------------------------------------------------- internals

    private MessageResponse buildSingle(Message message) {
        List<Attachment> attachments = message.isDeleted()
                ? List.of()
                : attachmentService.loadForMessages(List.of(message.getId()))
                        .getOrDefault(message.getId(), List.of());
        return assembler.toResponse(message, attachments, resolveReply(message.getReplyToId()));
    }

    private Message resolveReply(Long replyToId) {
        return replyToId == null ? null : messageRepository.findById(replyToId).orElse(null);
    }

    private void validateContent(SendMessageRequest req) {
        boolean hasAttachments = req.attachmentIds() != null && !req.attachmentIds().isEmpty();
        switch (req.type()) {
            case TEXT -> {
                if (!StringUtils.hasText(req.content())) {
                    throw new BadRequestException("Text messages require content.");
                }
            }
            case IMAGE, FILE -> {
                if (!hasAttachments) {
                    throw new BadRequestException("Image/file messages require at least one attachment.");
                }
            }
            default -> throw new BadRequestException("Unsupported message type.");
        }
    }

    private void validateReply(UUID conversationId, Long replyToId) {
        if (replyToId == null) {
            return;
        }
        Message target = messageRepository.findById(replyToId)
                .orElseThrow(() -> new BadRequestException("Replied-to message does not exist."));
        if (!target.getConversationId().equals(conversationId)) {
            throw new BadRequestException("Cannot reply to a message from another conversation.");
        }
    }

    private void guardNotBlockedDirect(UUID conversationId, UUID me) {
        List<ConversationMember> members = memberRepository.findByConversationIdAndLeftAtIsNull(conversationId);
        if (members.size() == 2) { // direct conversation
            members.stream()
                    .map(ConversationMember::getUserId)
                    .filter(id -> !id.equals(me))
                    .findFirst()
                    .ifPresent(other -> {
                        if (blockService.isBlockedBetween(me, other)) {
                            throw new ForbiddenException(ErrorCode.USER_BLOCKED,
                                    "Messaging is blocked between these users.");
                        }
                    });
        }
    }

    private Message requireMessage(Long id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Message not found."));
    }

    private void requireSender(Message message, UUID me) {
        // Membership + ownership: only the author may edit/delete their message.
        accessGuard.requireActiveMember(message.getConversationId(), me);
        if (!message.getSenderId().equals(me)) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN, "You can only modify your own messages.");
        }
    }

    private int clampLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        return Math.max(1, Math.min(limit, MAX_LIMIT));
    }
}
