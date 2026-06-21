package com.developer.chatappbackend.call;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.message.MessageAssembler;
import com.developer.chatappbackend.message.MessageRepository;
import com.developer.chatappbackend.message.MessageType;
import com.developer.chatappbackend.message.entity.Message;
import com.developer.chatappbackend.realtime.ChatEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Records the call lifecycle from the signaling stream (stateless relay stays in
 * CallController) and writes a CALL message into the conversation timeline on
 * terminal events — so calls and missed calls appear in chat history.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallService {

    private final CallRepository callRepository;
    private final MessageRepository messageRepository;
    private final MessageAssembler messageAssembler;
    private final ChatEventPublisher eventPublisher;

    @Transactional
    public void onSignal(UUID from, UUID conversationId, String callIdRaw, String type,
                         UUID to, String media) {
        UUID callId = parse(callIdRaw);
        if (callId == null) {
            return;
        }
        Optional<Call> existing = callRepository.findById(callId);

        switch (type == null ? "" : type.toUpperCase()) {
            case "OFFER" -> {
                if (existing.isEmpty() && to != null) {
                    Call call = new Call();
                    call.setId(callId);
                    call.setConversationId(conversationId);
                    call.setCallerId(from);
                    call.setCalleeId(to);
                    call.setMedia(CallMedia.from(media));
                    call.setStatus(CallStatus.RINGING);
                    callRepository.save(call);
                }
            }
            case "ANSWER" -> existing.filter(c -> c.getStatus() == CallStatus.RINGING).ifPresent(c -> {
                c.setStatus(CallStatus.ANSWERED);
                c.setAnsweredAt(Instant.now());
            });
            case "END" -> existing.filter(c -> !c.getStatus().isTerminal()).ifPresent(c -> {
                boolean wasAnswered = c.getStatus() == CallStatus.ANSWERED;
                terminate(c, wasAnswered ? CallStatus.ENDED : CallStatus.MISSED);
            });
            case "REJECT" -> existing.filter(c -> !c.getStatus().isTerminal())
                    .ifPresent(c -> terminate(c, CallStatus.DECLINED));
            case "CANCEL", "BUSY" -> existing.filter(c -> !c.getStatus().isTerminal())
                    .ifPresent(c -> terminate(c, CallStatus.MISSED));
            default -> { /* ICE and others carry no lifecycle change */ }
        }
    }

    private void terminate(Call call, CallStatus status) {
        call.setStatus(status);
        call.setEndedAt(Instant.now());
        emitCallMessage(call);
    }

    private void emitCallMessage(Call call) {
        Message m = new Message();
        m.setConversationId(call.getConversationId());
        m.setSenderId(call.getCallerId());
        m.setMessageType(MessageType.CALL);
        m.setContent(describe(call));
        m.setClientMessageId(Uuids.v7());
        messageRepository.save(m);
        eventPublisher.messageSent(messageAssembler.toResponse(m, List.of(), null));
    }

    private String describe(Call call) {
        String kind = call.getMedia() == CallMedia.VIDEO ? "video" : "voice";
        return switch (call.getStatus()) {
            case MISSED -> "Missed " + kind + " call";
            case DECLINED -> capitalize(kind) + " call declined";
            case ENDED -> {
                Instant start = call.getAnsweredAt() != null ? call.getAnsweredAt() : call.getStartedAt();
                yield capitalize(kind) + " call · " + formatDuration(Duration.between(start, call.getEndedAt()));
            }
            default -> capitalize(kind) + " call";
        };
    }

    private static String formatDuration(Duration d) {
        long s = Math.max(0, d.getSeconds());
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static String capitalize(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static UUID parse(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
