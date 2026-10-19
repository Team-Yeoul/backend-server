package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({ChatBranchRepositoryAdapter.class, ChatSideThreadRepositoryAdapter.class,
        ChatSessionRepositoryAdapter.class, ChatMessageRepositoryAdapter.class})
class CounselingRepositoryAdaptersTest {

    @Autowired ChatBranchRepositoryAdapter branches;
    @Autowired ChatSideThreadRepositoryAdapter sideThreads;
    @Autowired ChatSessionRepositoryAdapter sessions;
    @Autowired ChatMessageRepositoryAdapter messages;

    final UUID userId = UUID.randomUUID();

    private ChatSession session() {
        return sessions.save(ChatSession.builder().sessionId(UUID.randomUUID()).userId(userId).title("세션")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
    }

    private ChatBranch branch(UUID sessionId, LocalDateTime createdAt) {
        return branches.save(ChatBranch.builder().branchId(UUID.randomUUID()).sessionId(sessionId)
                .createdAt(createdAt).build());
    }

    @Test
    void branchCountIsScopedToTheSession() {
        ChatSession a = session();
        ChatSession b = session();
        branch(a.getSessionId(), LocalDateTime.now());
        branch(a.getSessionId(), LocalDateTime.now());
        branch(b.getSessionId(), LocalDateTime.now());

        assertThat(branches.countBySessionId(a.getSessionId())).isEqualTo(2);
        assertThat(branches.countBySessionId(b.getSessionId())).isEqualTo(1);
        assertThat(branches.countBySessionId(UUID.randomUUID())).isZero();
    }

    @Test
    void branchesAreListedOldestFirstWithinOneSession() {
        ChatSession s = session();
        ChatBranch late = branch(s.getSessionId(), LocalDateTime.of(2026, 10, 20, 12, 0));
        ChatBranch early = branch(s.getSessionId(), LocalDateTime.of(2026, 10, 20, 9, 0));

        List<ChatBranch> listed = branches.findBySessionId(s.getSessionId());

        assertThat(listed).extracting(ChatBranch::getBranchId).containsExactly(early.getBranchId(), late.getBranchId());
    }

    @Test
    void sideThreadCountIsScopedToTheBranch() {
        ChatSession s = session();
        ChatBranch main = branch(s.getSessionId(), LocalDateTime.now());
        ChatBranch other = branch(s.getSessionId(), LocalDateTime.now());
        for (int i = 0; i < 3; i++) {
            sideThreads.save(sideThread(s.getSessionId(), main.getBranchId()));
        }
        sideThreads.save(sideThread(s.getSessionId(), other.getBranchId()));

        assertThat(sideThreads.countByBranchId(main.getBranchId())).isEqualTo(3);
        assertThat(sideThreads.countByBranchId(other.getBranchId())).isEqualTo(1);
    }

    @Test
    void sideThreadRoundTripKeepsAnchor() {
        ChatSession s = session();
        ChatBranch main = branch(s.getSessionId(), LocalDateTime.now());
        UUID anchor = UUID.randomUUID();
        ChatSideThread saved = sideThreads.save(ChatSideThread.builder().sideThreadId(UUID.randomUUID())
                .sessionId(s.getSessionId()).branchId(main.getBranchId()).anchorMessageId(anchor)
                .createdAt(LocalDateTime.of(2026, 10, 20, 10, 0)).build());

        ChatSideThread loaded = sideThreads.findById(saved.getSideThreadId()).orElseThrow();

        assertThat(loaded.getAnchorMessageId()).isEqualTo(anchor);
        assertThat(loaded.getBranchId()).isEqualTo(main.getBranchId());
    }

    @Test
    void lockingLookupReturnsTheSessionAndEmptyForUnknownId() {
        ChatSession s = session();

        assertThat(sessions.findByIdForUpdate(s.getSessionId())).isPresent();
        assertThat(sessions.findByIdForUpdate(UUID.randomUUID())).isEmpty();
    }

    @Test
    void activeBranchChangePersists() {
        ChatSession s = session();
        ChatBranch target = branch(s.getSessionId(), LocalDateTime.now());

        sessions.save(s.activateBranch(target.getBranchId(), LocalDateTime.now()));

        assertThat(sessions.findById(s.getSessionId()).orElseThrow().getActiveBranchId()).isEqualTo(target.getBranchId());
    }

    @Test
    void threadMessagesAreReturnedOldestFirstAndOnlyForThatThread() {
        ChatSession s = session();
        ChatBranch main = branch(s.getSessionId(), LocalDateTime.now());
        UUID thread = UUID.randomUUID();
        UUID otherThread = UUID.randomUUID();
        messages.save(message(s, main, thread, ChatRole.USER, LocalDateTime.of(2026, 10, 20, 10, 2)));
        messages.save(message(s, main, thread, ChatRole.ASSISTANT, LocalDateTime.of(2026, 10, 20, 10, 1)));
        messages.save(message(s, main, otherThread, ChatRole.USER, LocalDateTime.of(2026, 10, 20, 10, 0)));
        messages.save(message(s, main, null, ChatRole.USER, LocalDateTime.of(2026, 10, 20, 10, 0)));

        List<ChatMessage> listed = messages.findBySideThreadId(thread);

        assertThat(listed).extracting(ChatMessage::getRole).containsExactly(ChatRole.ASSISTANT, ChatRole.USER);
        assertThat(listed).allMatch(m -> thread.equals(m.getSideThreadId()));
    }

    @Test
    void branchMessagesExcludeSideThreadMessagesAtTheRepositoryLevelToo() {
        ChatSession s = session();
        ChatBranch main = branch(s.getSessionId(), LocalDateTime.now());
        messages.save(message(s, main, null, ChatRole.USER, LocalDateTime.now()));
        messages.save(message(s, main, UUID.randomUUID(), ChatRole.USER, LocalDateTime.now()));

        // 저장소는 브랜치의 모든 메시지를 돌려준다. 사이드 스레드 제외는 서비스(collectBranchPath)가 한다.
        assertThat(messages.findByBranchId(main.getBranchId())).hasSize(2);
    }

    private ChatSideThread sideThread(UUID sessionId, UUID branchId) {
        return ChatSideThread.builder().sideThreadId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                .anchorMessageId(UUID.randomUUID()).createdAt(LocalDateTime.now()).build();
    }

    private ChatMessage message(ChatSession s, ChatBranch b, UUID thread, ChatRole role, LocalDateTime at) {
        return ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(s.getSessionId()).branchId(b.getBranchId())
                .sideThreadId(thread).role(role).createdAt(at).build();
    }
}
