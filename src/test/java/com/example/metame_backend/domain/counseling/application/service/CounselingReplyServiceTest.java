package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CounselingReplyServiceTest {
    @Mock SendChatMessageUseCase chatMessages;
    @Mock CounselingAIPort counselingAI;
    CounselingReplyService service;
    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        service = new CounselingReplyService(chatMessages, counselingAI);
    }

    @Test
    void userMessageIsAnsweredWithFullBranchHistory() {
        var user = result(ChatRole.USER, "요즘 자꾸 미뤄요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "요즘 자꾸 미뤄요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId))
                .willReturn(List.of(result(ChatRole.USER, "안녕"), result(ChatRole.ASSISTANT, "안녕하세요"), user));
        given(counselingAI.generateReply(any())).willReturn("  어떤 일을 미루게 되나요?  ");
        var assistant = result(ChatRole.ASSISTANT, "어떤 일을 미루게 되나요?");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "어떤 일을 미루게 되나요?"))
                .willReturn(assistant);

        var result = service.sendUserMessage(userId, sessionId, branchId, "요즘 자꾸 미뤄요");

        assertThat(result.replyStatus()).isEqualTo(ReplyStatus.CREATED);
        assertThat(result.assistantMessage()).isSameAs(assistant);
        verify(counselingAI).generateReply(List.of(
                new CounselingAIPort.Turn(ChatRole.USER, "안녕"),
                new CounselingAIPort.Turn(ChatRole.ASSISTANT, "안녕하세요"),
                new CounselingAIPort.Turn(ChatRole.USER, "요즘 자꾸 미뤄요")));
    }

    @Test
    void aiFailureKeepsUserMessageAndReportsFailed() {
        var user = result(ChatRole.USER, "hi");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "hi")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any())).willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

        var result = service.sendUserMessage(userId, sessionId, branchId, "hi");

        assertThat(result.userMessage()).isSameAs(user);
        assertThat(result.assistantMessage()).isNull();
        assertThat(result.replyStatus()).isEqualTo(ReplyStatus.FAILED);
    }

    @Test
    void retryRejectsBranchWhoseLastMessageIsAlreadyAnswered() {
        given(chatMessages.listBranchMessages(userId, sessionId, branchId))
                .willReturn(List.of(result(ChatRole.USER, "hi"), result(ChatRole.ASSISTANT, "hello")));

        assertThatThrownBy(() -> service.replyToLatest(userId, sessionId, branchId))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
        verify(counselingAI, never()).generateReply(any());
        verify(chatMessages, never()).sendMessage(any(), any(), any(), eq(ChatRole.ASSISTANT), any());
    }

    private ChatMessageResult result(ChatRole role, String content) {
        return new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).role(role).build(), content);
    }
}
