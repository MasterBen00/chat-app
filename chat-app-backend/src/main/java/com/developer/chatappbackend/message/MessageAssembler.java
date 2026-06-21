package com.developer.chatappbackend.message;

import com.developer.chatappbackend.attachment.AttachmentService;
import com.developer.chatappbackend.attachment.entity.Attachment;
import com.developer.chatappbackend.message.dto.MessageResponse;
import com.developer.chatappbackend.message.entity.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Builds {@link MessageResponse}s, batching attachment + reply-target loads. */
@Component
@RequiredArgsConstructor
public class MessageAssembler {

    private static final int PREVIEW_LEN = 140;

    private final AttachmentService attachmentService;
    private final MessageRepository messageRepository;

    public MessageResponse toResponse(Message m, List<Attachment> attachments, Message replyTo) {
        boolean deleted = m.isDeleted();
        return new MessageResponse(
                m.getId(),
                m.getConversationId(),
                m.getSenderId(),
                m.getMessageType(),
                deleted ? null : m.getContent(),
                m.getReplyToId(),
                toReplyPreview(replyTo),
                deleted ? List.of() : attachmentService.toResponses(attachments),
                m.getCreatedAt(),
                m.getEditedAt(),
                m.getDeletedAt());
    }

    /** Convert a keyset page of messages, batch-loading attachments and reply targets. */
    public List<MessageResponse> toPage(List<Message> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        List<Long> ids = messages.stream().map(Message::getId).toList();
        Map<Long, List<Attachment>> attachments = attachmentService.loadForMessages(ids);

        Set<Long> replyIds = messages.stream()
                .map(Message::getReplyToId).filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Message> replies = replyIds.isEmpty() ? Map.of()
                : messageRepository.findByIdIn(replyIds).stream()
                        .collect(Collectors.toMap(Message::getId, Function.identity()));

        return messages.stream()
                .map(m -> toResponse(m,
                        attachments.getOrDefault(m.getId(), List.of()),
                        m.getReplyToId() == null ? null : replies.get(m.getReplyToId())))
                .toList();
    }

    private MessageResponse.ReplyPreview toReplyPreview(Message replyTo) {
        if (replyTo == null) {
            return null;
        }
        boolean deleted = replyTo.isDeleted();
        String content = deleted ? null : truncate(replyTo.getContent());
        return new MessageResponse.ReplyPreview(replyTo.getId(), replyTo.getSenderId(), content, deleted);
    }

    private String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() <= PREVIEW_LEN ? s : s.substring(0, PREVIEW_LEN) + "…";
    }
}
