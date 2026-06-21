package com.developer.chatappbackend.message;

import com.developer.chatappbackend.common.Uuids;
import com.developer.chatappbackend.conversation.ConversationMemberRepository;
import com.developer.chatappbackend.conversation.ConversationRepository;
import com.developer.chatappbackend.conversation.ConversationSummaryView;
import com.developer.chatappbackend.conversation.ConversationType;
import com.developer.chatappbackend.conversation.MemberRole;
import com.developer.chatappbackend.conversation.entity.Conversation;
import com.developer.chatappbackend.conversation.entity.ConversationMember;
import com.developer.chatappbackend.message.entity.Message;
import com.developer.chatappbackend.support.AbstractIntegrationTest;
import com.developer.chatappbackend.user.UserRepository;
import com.developer.chatappbackend.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the hand-written queries against real PostgreSQL: keyset pagination,
 * the unread watermark count, the native conversation-summary, and FTS search.
 * {@code @Transactional} rolls each test back.
 */
@Transactional
class RepositoryQueriesTest extends AbstractIntegrationTest {

    @Autowired UserRepository users;
    @Autowired ConversationRepository conversations;
    @Autowired ConversationMemberRepository members;
    @Autowired MessageRepository messages;

    private static final java.util.concurrent.atomic.AtomicInteger SEQ =
            new java.util.concurrent.atomic.AtomicInteger();

    private User newUser() {
        int n = SEQ.incrementAndGet();
        User u = new User();
        u.setId(Uuids.v7());
        u.setEmail("user" + n + "@x.com");
        u.setUsername("user" + n);
        u.setDisplayName("User " + n);
        u.setPasswordHash("x");
        return users.saveAndFlush(u);
    }

    private Conversation newGroup(UUID creator) {
        Conversation c = new Conversation();
        c.setId(Uuids.v7());
        c.setType(ConversationType.GROUP);
        c.setName("Test");
        c.setCreatedBy(creator);
        return conversations.saveAndFlush(c);
    }

    private void addMember(UUID cid, UUID uid) {
        ConversationMember m = new ConversationMember();
        m.setConversationId(cid);
        m.setUserId(uid);
        m.setRole(MemberRole.MEMBER);
        members.saveAndFlush(m);
    }

    private Message send(UUID cid, UUID sender, String content) {
        Message m = new Message();
        m.setConversationId(cid);
        m.setSenderId(sender);
        m.setMessageType(MessageType.TEXT);
        m.setContent(content);
        m.setClientMessageId(Uuids.v7());
        return messages.saveAndFlush(m);
    }

    @Test
    void keysetPaginationReturnsNewestFirstThenOlder() {
        User me = newUser();
        Conversation c = newGroup(me.getId());
        addMember(c.getId(), me.getId());
        for (int i = 1; i <= 5; i++) send(c.getId(), me.getId(), "m" + i);

        List<Message> firstPage = messages.findByConversationIdOrderByIdDesc(c.getId(), Limit.of(3));
        assertThat(firstPage).hasSize(3);
        assertThat(firstPage.get(0).getContent()).isEqualTo("m5"); // newest first
        assertThat(firstPage.get(2).getContent()).isEqualTo("m3");

        Long cursor = firstPage.get(2).getId();
        List<Message> older =
                messages.findByConversationIdAndIdLessThanOrderByIdDesc(c.getId(), cursor, Limit.of(10));
        assertThat(older).extracting(Message::getContent).containsExactly("m2", "m1");
    }

    @Test
    void countUnreadExcludesOwnAndDeletedAndBelowWatermark() {
        User me = newUser();
        User other = newUser();
        Conversation c = newGroup(me.getId());
        addMember(c.getId(), me.getId());
        addMember(c.getId(), other.getId());

        Message first = send(c.getId(), other.getId(), "a"); // before watermark
        Message second = send(c.getId(), other.getId(), "b");
        send(c.getId(), me.getId(), "mine");                  // own — never unread
        Message deleted = send(c.getId(), other.getId(), "c");
        deleted.setDeletedAt(java.time.Instant.now());
        messages.saveAndFlush(deleted);

        long unread = messages.countUnread(c.getId(), first.getId(), me.getId());
        assertThat(unread).isEqualTo(1); // only "second": after watermark, not mine, not deleted
        assertThat(second.getId()).isGreaterThan(first.getId());
    }

    @Test
    void conversationSummaryReturnsLastMessageAndUnread() {
        User me = newUser();
        User other = newUser();
        Conversation c = newGroup(me.getId());
        addMember(c.getId(), me.getId());
        addMember(c.getId(), other.getId());
        send(c.getId(), other.getId(), "older");
        send(c.getId(), other.getId(), "newest");

        List<ConversationSummaryView> summaries = conversations.findSummariesForUser(me.getId(), 20, 0);
        ConversationSummaryView row = summaries.stream()
                .filter(s -> s.getConversationId().equals(c.getId())).findFirst().orElseThrow();
        assertThat(row.getLastMessageContent()).isEqualTo("newest");
        assertThat(row.getUnreadCount()).isEqualTo(2);
    }

    @Test
    void fullTextSearchFindsByWord() {
        User me = newUser();
        Conversation c = newGroup(me.getId());
        addMember(c.getId(), me.getId());
        send(c.getId(), me.getId(), "the quick brown fox");
        send(c.getId(), me.getId(), "nothing relevant here");

        List<Message> hits = messages.search(c.getId(), "brown", null, 10);
        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).getContent()).contains("brown");
    }
}
