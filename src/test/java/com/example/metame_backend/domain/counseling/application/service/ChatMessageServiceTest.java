package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.*;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class ChatMessageServiceTest {
    @Mock ChatMessageRepositoryPort messages;
    @Mock ChatBranchRepositoryPort branches;
    @Mock GetChatSessionUseCase sessions;
    ChatMessageService service;
    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final UUID messageId = UUID.randomUUID();
    final UUID revisionId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        service = new ChatMessageService(messages, branches, sessions);
    }

    @Test
    void revisionBecomesActiveAndIsReturned() {
        ownedBranch();
        given(messages.findById(messageId)).willReturn(Optional.of(message(sessionId)));
        given(messages.findRevisionsByMessageId(messageId)).willReturn(List.of(MessageRevision.builder()
                .revisionId(revisionId).messageId(messageId).revisionNo(1).content("old").build()));
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        var result = service.reviseMessage(userId, sessionId, messageId, "new");

        assertThat(result.content()).isEqualTo("new");
        assertThat(result.message().getActiveRevisionId()).isNotEqualTo(revisionId);
        assertThat(result.message().getSelectedGenerationId()).isNull();
        verify(messages).saveRevision(org.mockito.ArgumentMatchers.argThat(revision ->
                revision.getRevisionId().equals(result.message().getActiveRevisionId())
                        && revision.getRevisionNo() == 2 && revision.getContent().equals("new")));
    }

    @Test
    void cannotReviseMessageFromAnotherSession() {
        given(messages.findById(messageId)).willReturn(Optional.of(message(UUID.randomUUID())));
        assertThatThrownBy(() -> service.reviseMessage(userId, sessionId, messageId, "new"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verify(messages, never()).saveRevision(any());
        verify(messages, never()).save(any());
    }

    @Test
    void cannotReadRevisionBelongingToAnotherMessage() {
        ownedBranch();
        given(messages.findByBranchId(branchId)).willReturn(List.of(message(sessionId)));
        given(messages.findRevisionsByIds(List.of(revisionId))).willReturn(List.of(MessageRevision.builder()
                .revisionId(revisionId).messageId(UUID.randomUUID()).content("private").build()));
        assertThatThrownBy(() -> service.listBranchMessages(userId, sessionId, branchId))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Test
    void missingContentDoesNotProduceMisleadingEmptyMessage() {
        ownedBranch();
        given(messages.findByBranchId(branchId)).willReturn(List.of(message(sessionId)));
        assertThatThrownBy(() -> service.listBranchMessages(userId, sessionId, branchId))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void ownedBranch() {
        given(branches.findById(branchId)).willReturn(Optional.of(ChatBranch.builder()
                .branchId(branchId).sessionId(sessionId).build()));
    }

    private ChatMessage message(UUID session) {
        return ChatMessage.builder().messageId(messageId).sessionId(session).branchId(branchId)
                .role(ChatRole.USER).activeRevisionId(revisionId).build();
    }
}
