package com.developer.chatappbackend.conversation;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.conversation.dto.ConversationResponse;
import com.developer.chatappbackend.conversation.dto.CreateGroupRequest;
import com.developer.chatappbackend.conversation.dto.UpdateConversationRequest;
import com.developer.chatappbackend.conversation.entity.Conversation;
import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.exception.ErrorCode;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.ForbiddenException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import com.developer.chatappbackend.message.MessageAssembler;
import com.developer.chatappbackend.message.MessageRepository;
import com.developer.chatappbackend.message.MessageType;
import com.developer.chatappbackend.message.entity.Message;
import com.developer.chatappbackend.realtime.ChatEventPublisher;
import com.developer.chatappbackend.user.BlockService;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final BlockService blockService;
    private final ConversationAccessGuard accessGuard;
    private final ConversationAssembler assembler;
    private final MessageAssembler messageAssembler;
    private final com.developer.chatappbackend.attachment.storage.StorageService storageService;
    private final ChatEventPublisher eventPublisher;

    // ----------------------------------------------------------------- create

    @Transactional
    public ConversationResponse createDirect(UUID me, UUID otherUserId) {
        if (me.equals(otherUserId)) {
            throw new BadRequestException("Cannot start a direct chat with yourself.");
        }
        if (!userRepository.existsById(otherUserId)) {
            throw new NotFoundException("User not found.");
        }
        if (blockService.isBlockedBetween(me, otherUserId)) {
            throw new ForbiddenException(ErrorCode.USER_BLOCKED, "Messaging is blocked between these users.");
        }

        String directKey = directKey(me, otherUserId);
        Conversation conversation = conversationRepository.findByDirectKey(directKey)
                .orElseGet(() -> {
                    Conversation c = new Conversation();
                    c.setId(Uuids.v7());
                    c.setType(ConversationType.DIRECT);
                    c.setCreatedBy(me);
                    c.setDirectKey(directKey);
                    conversationRepository.save(c);
                    addMember(c.getId(), me, MemberRole.MEMBER);
                    addMember(c.getId(), otherUserId, MemberRole.MEMBER);
                    return c;
                });

        return getResponse(conversation, me);
    }

    @Transactional
    public ConversationResponse createGroup(UUID me, CreateGroupRequest req) {
        Conversation c = new Conversation();
        c.setId(Uuids.v7());
        c.setType(ConversationType.GROUP);
        c.setName(req.name().trim());
        c.setDescription(req.description());
        c.setCreatedBy(me);
        conversationRepository.save(c);

        addMember(c.getId(), me, MemberRole.OWNER);

        Set<UUID> invitees = new LinkedHashSet<>(req.memberIds() == null ? List.of() : req.memberIds());
        invitees.remove(me);
        if (!invitees.isEmpty()) {
            List<UUID> existing = userRepository.findByIdIn(invitees).stream().map(User::getId).toList();
            if (existing.size() != invitees.size()) {
                throw new BadRequestException("One or more invited users do not exist.");
            }
            existing.forEach(id -> addMember(c.getId(), id, MemberRole.MEMBER));
        }
        systemMessage(c.getId(), me, nameOf(me) + " created the group");
        return getResponse(c, me);
    }

    // ------------------------------------------------------------------- read

    @Transactional(readOnly = true)
    public ConversationResponse get(UUID me, UUID conversationId) {
        accessGuard.requireActiveMember(conversationId, me);
        Conversation c = requireConversation(conversationId);
        return getResponse(c, me);
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> list(UUID me, int page, int size) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        long offset = (long) Math.max(0, page) * boundedSize;
        List<ConversationSummaryView> summaries =
                conversationRepository.findSummariesForUser(me, boundedSize, offset);
        if (summaries.isEmpty()) {
            return List.of();
        }
        List<UUID> convIds = summaries.stream().map(ConversationSummaryView::getConversationId).toList();

        Map<UUID, List<ConversationMember>> membersByConv = new java.util.HashMap<>();
        memberRepository.findByConversationIdInAndLeftAtIsNull(convIds)
                .forEach(m -> membersByConv.computeIfAbsent(m.getConversationId(), k -> new ArrayList<>()).add(m));

        Set<UUID> userIds = new LinkedHashSet<>();
        membersByConv.values().forEach(list -> list.forEach(m -> userIds.add(m.getUserId())));
        Map<UUID, User> users = assembler.loadUsers(userIds);

        List<Conversation> conversations = conversationRepository.findAllById(convIds);
        Map<UUID, Conversation> convById = new java.util.HashMap<>();
        conversations.forEach(c -> convById.put(c.getId(), c));

        List<ConversationResponse> result = new ArrayList<>(summaries.size());
        for (ConversationSummaryView v : summaries) {
            Conversation c = convById.get(v.getConversationId());
            if (c == null) {
                continue;
            }
            List<ConversationMember> members = membersByConv.getOrDefault(c.getId(), List.of());
            result.add(assembler.build(c, members, users, assembler.previewFromSummary(v), v.getUnreadCount(), me));
        }
        return result;
    }

    // ----------------------------------------------------------------- mutate

    @Transactional
    public ConversationResponse update(UUID me, UUID conversationId, UpdateConversationRequest req) {
        accessGuard.requireAdminOrOwner(conversationId, me);
        Conversation c = requireGroup(conversationId);
        if (StringUtils.hasText(req.name())) {
            c.setName(req.name().trim());
        }
        if (req.description() != null) {
            c.setDescription(req.description());
        }
        return getResponse(c, me);
    }

    @Transactional
    public ConversationResponse updateAvatar(UUID me, UUID conversationId, MultipartFile file) {
        accessGuard.requireAdminOrOwner(conversationId, me);
        Conversation c = requireGroup(conversationId);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Avatar image is required.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BadRequestException("Could not read uploaded image.");
        }
        var stored = storageService.store(bytes, file.getOriginalFilename(), file.getContentType());
        c.setAvatar(storageService.publicUrl(stored.storageKey()));
        return getResponse(c, me);
    }

    @Transactional
    public ConversationResponse addMembers(UUID me, UUID conversationId, List<UUID> userIds) {
        accessGuard.requireAdminOrOwner(conversationId, me);
        Conversation c = requireGroup(conversationId);

        Set<UUID> ids = new LinkedHashSet<>(userIds);
        List<User> users = userRepository.findByIdIn(ids);
        if (users.size() != ids.size()) {
            throw new BadRequestException("One or more users do not exist.");
        }
        for (User u : users) {
            memberRepository.findByConversationIdAndUserId(conversationId, u.getId()).ifPresentOrElse(
                    existingMember -> {
                        if (!existingMember.isActive()) {
                            existingMember.setLeftAt(null);
                            existingMember.setRole(MemberRole.MEMBER);
                        }
                    },
                    () -> addMember(conversationId, u.getId(), MemberRole.MEMBER));
        }
        String added = users.stream().map(User::getDisplayName).collect(java.util.stream.Collectors.joining(", "));
        systemMessage(conversationId, me, nameOf(me) + " added " + added);
        return getResponse(c, me);
    }

    @Transactional
    public void removeMember(UUID me, UUID conversationId, UUID targetUserId) {
        accessGuard.requireAdminOrOwner(conversationId, me);
        requireGroup(conversationId);
        ConversationMember target = memberRepository.findByConversationIdAndUserId(conversationId, targetUserId)
                .filter(ConversationMember::isActive)
                .orElseThrow(() -> new NotFoundException("Member not found."));
        if (target.getRole() == MemberRole.OWNER) {
            throw new BadRequestException("The owner cannot be removed; transfer ownership or delete the group.");
        }
        target.setLeftAt(java.time.Instant.now());
        systemMessage(conversationId, me, nameOf(me) + " removed " + nameOf(targetUserId));
    }

    @Transactional
    public void leave(UUID me, UUID conversationId) {
        ConversationMember member = accessGuard.requireActiveMember(conversationId, me);
        Conversation c = requireConversation(conversationId);
        member.setLeftAt(java.time.Instant.now());

        // If the owner leaves a group with remaining members, promote the longest-tenured one.
        if (c.isGroup() && member.getRole() == MemberRole.OWNER) {
            memberRepository.findByConversationIdAndLeftAtIsNull(conversationId).stream()
                    .filter(m -> !m.getUserId().equals(me))
                    .min(java.util.Comparator.comparing(ConversationMember::getJoinedAt))
                    .ifPresent(next -> next.setRole(MemberRole.OWNER));
        }
        if (c.isGroup()) {
            systemMessage(conversationId, me, nameOf(me) + " left");
        }
    }

    @Transactional
    public ConversationResponse setMuted(UUID me, UUID conversationId, boolean muted) {
        ConversationMember member = accessGuard.requireActiveMember(conversationId, me);
        member.setMuted(muted);
        return getResponse(requireConversation(conversationId), me);
    }

    @Transactional
    public void markDelivered(UUID me, UUID conversationId, Long messageId) {
        ConversationMember member = accessGuard.requireActiveMember(conversationId, me);
        long current = member.getLastDeliveredMessageId() == null ? 0L : member.getLastDeliveredMessageId();
        if (messageId > current) {
            member.setLastDeliveredMessageId(messageId);
            eventPublisher.messageDelivered(conversationId, me, messageId);
        }
    }

    @Transactional
    public void markRead(UUID me, UUID conversationId, Long messageId) {
        ConversationMember member = accessGuard.requireActiveMember(conversationId, me);
        long current = member.getLastReadMessageId() == null ? 0L : member.getLastReadMessageId();
        if (messageId > current) {
            member.setLastReadMessageId(messageId);
            eventPublisher.messageRead(conversationId, me, messageId);
        }
    }

    // ------------------------------------------------------------- internals

    private ConversationResponse getResponse(Conversation c, UUID me) {
        List<ConversationMember> members = memberRepository.findByConversationIdAndLeftAtIsNull(c.getId());
        long unread = members.stream()
                .filter(m -> m.getUserId().equals(me))
                .findFirst()
                .map(m -> messageRepository.countUnread(c.getId(),
                        m.getLastReadMessageId() == null ? 0L : m.getLastReadMessageId(), me))
                .orElse(0L);
        return assembler.toResponse(c, members, null, unread, me);
    }

    /** Persist a SYSTEM message (group lifecycle event) and broadcast it live. */
    private void systemMessage(UUID conversationId, UUID actorId, String text) {
        Message m = new Message();
        m.setConversationId(conversationId);
        m.setSenderId(actorId);
        m.setMessageType(MessageType.SYSTEM);
        m.setContent(text);
        m.setClientMessageId(Uuids.v7());
        messageRepository.save(m);
        eventPublisher.messageSent(messageAssembler.toResponse(m, List.of(), null));
    }

    private String nameOf(UUID userId) {
        return userRepository.findById(userId).map(User::getDisplayName).orElse("Someone");
    }

    private void addMember(UUID conversationId, UUID userId, MemberRole role) {
        ConversationMember member = new ConversationMember();
        member.setConversationId(conversationId);
        member.setUserId(userId);
        member.setRole(role);
        memberRepository.save(member);
    }

    private Conversation requireConversation(UUID id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
    }

    private Conversation requireGroup(UUID id) {
        Conversation c = requireConversation(id);
        if (!c.isGroup()) {
            throw new BadRequestException("This operation is only valid for group conversations.");
        }
        return c;
    }

    private static String directKey(UUID a, UUID b) {
        return a.compareTo(b) <= 0 ? a + ":" + b : b + ":" + a;
    }
}
