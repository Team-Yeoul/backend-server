package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatSessionServiceTest {
    @Mock ChatSessionRepositoryPort sessions;
    @Mock ChatBranchRepositoryPort branches;
    ChatSessionService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        service = new ChatSessionService(sessions, branches);
    }

    @Nested
    class Create {

        @Test
        void createsSessionWithMainBranchAsActiveBranch() {
            given(sessions.save(any())).willAnswer(inv -> inv.getArgument(0));
            given(branches.save(any())).willAnswer(inv -> inv.getArgument(0));

            ChatSession created = service.createSession(userId, "진로");

            assertThat(created.getUserId()).isEqualTo(userId);
            assertThat(created.getTitle()).isEqualTo("진로");
            ArgumentCaptor<ChatBranch> branch = ArgumentCaptor.forClass(ChatBranch.class);
            verify(branches).save(branch.capture());
            assertThat(created.getActiveBranchId()).isEqualTo(branch.getValue().getBranchId());
            assertThat(branch.getValue().getParentBranchId()).isNull();
            assertThat(branch.getValue().getForkMessageId()).isNull();
        }
    }

    @Nested
    class Delete {

        @Test
        void ownerCanDeleteTheirSession() {
            given(sessions.findById(sessionId)).willReturn(Optional.of(session(userId)));

            service.deleteSession(userId, sessionId);

            verify(sessions).deleteById(sessionId);
        }

        @Test
        void otherUserCannotDeleteAndNothingIsRemoved() {
            given(sessions.findById(sessionId)).willReturn(Optional.of(session(UUID.randomUUID())));

            assertError(() -> service.deleteSession(userId, sessionId), ErrorCode.FORBIDDEN);
            verify(sessions, never()).deleteById(any());
        }

        @Test
        void deletingMissingSessionIsNotFoundAndNothingIsRemoved() {
            given(sessions.findById(sessionId)).willReturn(Optional.empty());

            assertError(() -> service.deleteSession(userId, sessionId), ErrorCode.RESOURCE_NOT_FOUND);
            verify(sessions, never()).deleteById(any());
        }

        @Test
        void deletingTwiceReportsNotFoundTheSecondTime() {
            given(sessions.findById(sessionId)).willReturn(Optional.of(session(userId)), Optional.empty());
            service.deleteSession(userId, sessionId);

            assertError(() -> service.deleteSession(userId, sessionId), ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    @Nested
    class Read {

        @Test
        void otherUserCannotReadSession() {
            given(sessions.findById(sessionId)).willReturn(Optional.of(session(UUID.randomUUID())));

            assertError(() -> service.getSession(userId, sessionId), ErrorCode.FORBIDDEN);
        }

        @Test
        void listReturnsOnlyCallersSessions() {
            given(sessions.findByUserId(userId)).willReturn(List.of(session(userId)));

            assertThat(service.listUserSessions(userId)).hasSize(1);
        }
    }

    private ChatSession session(UUID owner) {
        return ChatSession.builder().sessionId(sessionId).userId(owner).title("t").activeBranchId(UUID.randomUUID())
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }
}
