package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.ResponseTraceStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CounselingReplyServiceTest {
    @Mock SendChatMessageUseCase chatMessages;
    @Mock ChatBranchUseCase chatBranches;
    @Mock CounselingAIPort counselingAI;
    @Mock UserStylePort userStyles;
    @Mock MemoryRetrievalUseCase memories;
    @Mock ResponseTraceStorePort traces;
    @Mock com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort crisisLogs;
    CounselingReplyService service;
    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        org.mockito.BDDMockito.lenient().when(memories.search(any(), any(), any(), anyInt()))
                .thenReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of()));
        service = new CounselingReplyService(chatMessages, chatBranches, counselingAI, userStyles, memories, traces,
                new CrisisGate(crisisLogs), "bedrock", "model");
    }

    @Test
    void retrievedMemoriesArePassedToTheReplyWithTheLatestUserMessageAsQuery() {
        var user = result(ChatRole.USER, "회사 일이 너무 힘들어");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "회사 일이 너무 힘들어")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(memories.search(userId, "회사 일이 너무 힘들어", null, MemoryRecall.MAX_RECALLED_MEMORIES))
                .willReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of(new RetrievedMemory("상사 평가를 걱정하는 편이다", null, 0.8, 0.5))));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("답");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "답")).willReturn(result(ChatRole.ASSISTANT, "답"));

        service.sendUserMessage(userId, sessionId, branchId, "회사 일이 너무 힘들어");

        verify(counselingAI).generateReply(any(), any(), eq(List.of("상사 평가를 걱정하는 편이다")));
    }

    @Test
    void memoryRecallFailureStillProducesAReplyWithoutMemories() {
        var user = result(ChatRole.USER, "hi");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "hi")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(memories.search(any(), any(), any(), anyInt())).willThrow(new RuntimeException("db down"));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("답");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "답")).willReturn(result(ChatRole.ASSISTANT, "답"));

        var result = service.sendUserMessage(userId, sessionId, branchId, "hi");

        assertThat(result.replyStatus()).isEqualTo(ReplyStatus.CREATED);
        verify(counselingAI).generateReply(any(), any(), eq(List.of()));
    }

    @Test
    void userMessageIsAnsweredWithFullBranchHistory() {
        var user = result(ChatRole.USER, "요즘 자꾸 미뤄요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "요즘 자꾸 미뤄요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId))
                .willReturn(List.of(result(ChatRole.USER, "안녕"), result(ChatRole.ASSISTANT, "안녕하세요"), user));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("  어떤 일을 미루게 되나요?  ");
        var assistant = result(ChatRole.ASSISTANT, "어떤 일을 미루게 되나요?");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "어떤 일을 미루게 되나요?"))
                .willReturn(assistant);

        var result = service.sendUserMessage(userId, sessionId, branchId, "요즘 자꾸 미뤄요");

        assertThat(result.replyStatus()).isEqualTo(ReplyStatus.CREATED);
        assertThat(result.assistantMessage()).isSameAs(assistant);
        verify(counselingAI).generateReply(eq(List.of(
                new CounselingAIPort.Turn(ChatRole.USER, "안녕"),
                new CounselingAIPort.Turn(ChatRole.ASSISTANT, "안녕하세요"),
                new CounselingAIPort.Turn(ChatRole.USER, "요즘 자꾸 미뤄요"))), any(), any());
    }

    @Test
    void aiFailureKeepsUserMessageAndReportsFailed() {
        var user = result(ChatRole.USER, "hi");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "hi")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any(), any(), any())).willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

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
        verify(counselingAI, never()).generateReply(any(), any(), any());
        verify(chatMessages, never()).sendMessage(any(), any(), any(), eq(ChatRole.ASSISTANT), any());
    }

    @Test
    void regenerationForksAtThePrecedingUserMessageAndUsesOnlyEarlierContext() {
        var first = result(ChatRole.USER, "안녕");
        var answer = result(ChatRole.ASSISTANT, "안녕하세요");
        var later = result(ChatRole.USER, "나중 질문");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(first, answer, later));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("  다른 답변  ");
        var saved = result(ChatRole.ASSISTANT, "다른 답변");
        given(chatBranches.createRegenerationBranch(userId, sessionId, first.message().getMessageId(), "다른 답변"))
                .willReturn(new ChatBranchUseCase.RegenerationResult(null, saved));

        var reply = service.regenerateReply(userId, sessionId, branchId, answer.message().getMessageId());

        assertThat(reply).isEqualTo(saved);
        verify(counselingAI).generateReply(eq(List.of(new CounselingAIPort.Turn(ChatRole.USER, "안녕"))), any(), any());
        verify(chatBranches).createRegenerationBranch(userId, sessionId, first.message().getMessageId(), "다른 답변");
    }

    @Test
    void regenerationAiFailureCreatesNoBranch() {
        var user = result(ChatRole.USER, "질문");
        var answer = result(ChatRole.ASSISTANT, "답");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user, answer));
        given(counselingAI.generateReply(any(), any(), any())).willThrow(new RuntimeException("LLM down"));

        assertThatThrownBy(() -> service.regenerateReply(userId, sessionId, branchId, answer.message().getMessageId()))
                .isInstanceOf(RuntimeException.class);
        verify(chatBranches, never()).createRegenerationBranch(any(), any(), any(), any());
    }

    @Test
    void regenerationBlankAiReplyCreatesNoBranchAndReportsLlmFailure() {
        var user = result(ChatRole.USER, "질문");
        var answer = result(ChatRole.ASSISTANT, "답");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user, answer));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("  ");

        assertThatThrownBy(() -> service.regenerateReply(userId, sessionId, branchId, answer.message().getMessageId()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
        verify(chatBranches, never()).createRegenerationBranch(any(), any(), any(), any());
    }

    @Test
    void regenerationContextBoundary_twentyTurnsMaximumEndingWithForkUserMessage() {
        // 25개 대화 뒤 마지막 AI 답변(인덱스 24)을 재생성: 문맥은 직전 20개(인덱스 4..23)만 사용한다
        List<ChatMessageResult> history = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            // 인덱스 23이 USER가 되도록 교대 (분기 지점 = 인덱스 23)
            history.add(result(i % 2 == 1 ? ChatRole.USER : ChatRole.ASSISTANT, "m" + i));
        }
        var target = result(ChatRole.ASSISTANT, "old reply");
        history.add(target);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(history);
        given(counselingAI.generateReply(any(), any(), any())).willReturn("새 답");
        given(chatBranches.createRegenerationBranch(any(), any(), any(), any()))
                .willReturn(new ChatBranchUseCase.RegenerationResult(null, result(ChatRole.ASSISTANT, "새 답")));

        service.regenerateReply(userId, sessionId, branchId, target.message().getMessageId());

        verify(counselingAI).generateReply(argThat(turns -> turns.size() == CounselingLimits.MAX_HISTORY
                && turns.get(turns.size() - 1).role() == ChatRole.USER
                && turns.get(0).content().equals("m4")), any(), any());
        verify(chatBranches).createRegenerationBranch(userId, sessionId, history.get(23).message().getMessageId(), "새 답");
    }

    @Test
    void regenerationOfTheFirstReplyForksAtItsSingleUserMessage() {
        var user = result(ChatRole.USER, "첫 질문");
        var answer = result(ChatRole.ASSISTANT, "첫 답");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user, answer));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("새 첫 답");
        given(chatBranches.createRegenerationBranch(any(), any(), any(), any()))
                .willReturn(new ChatBranchUseCase.RegenerationResult(null, result(ChatRole.ASSISTANT, "새 첫 답")));

        service.regenerateReply(userId, sessionId, branchId, answer.message().getMessageId());

        verify(counselingAI).generateReply(eq(List.of(new CounselingAIPort.Turn(ChatRole.USER, "첫 질문"))), any(), any());
        verify(chatBranches).createRegenerationBranch(userId, sessionId, user.message().getMessageId(), "새 첫 답");
    }

    @Test
    void regenerationOfUserMessageIsRejected() {
        var user = result(ChatRole.USER, "질문");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));

        assertThatThrownBy(() -> service.regenerateReply(userId, sessionId, branchId, user.message().getMessageId()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
        verify(counselingAI, never()).generateReply(any(), any(), any());
        verify(chatBranches, never()).createRegenerationBranch(any(), any(), any(), any());
    }

    @Test
    void regenerationOfAssistantWithoutPrecedingUserIsRejected() {
        var orphan = result(ChatRole.ASSISTANT, "먼저 말한 AI");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(orphan));

        assertThatThrownBy(() -> service.regenerateReply(userId, sessionId, branchId, orphan.message().getMessageId()))
                .isInstanceOf(BusinessException.class);
        verify(counselingAI, never()).generateReply(any(), any(), any());
    }

    @Test
    void regenerationOfUnknownMessageIsNotFound() {
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(result(ChatRole.USER, "q")));

        assertThatThrownBy(() -> service.regenerateReply(userId, sessionId, branchId, UUID.randomUUID()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Test
    void replyUsesTheUsersProfileStyle() {
        var style = new com.example.metame_backend.domain.counseling.domain.ConversationStyle(
                com.example.metame_backend.domain.counseling.domain.ConversationStyle.SpeechLevel.FRIENDLY_BANMAL,
                com.example.metame_backend.domain.counseling.domain.ConversationStyle.FeedbackStyle.FRANK);
        given(userStyles.styleOf(userId)).willReturn(style);
        var user = result(ChatRole.USER, "질문");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "질문")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("답");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "답"))
                .willReturn(result(ChatRole.ASSISTANT, "답"));

        service.sendUserMessage(userId, sessionId, branchId, "질문");

        verify(counselingAI).generateReply(any(), eq(style), any());
    }

    @Test
    void regenerationAlsoUsesTheUsersProfileStyle() {
        var style = com.example.metame_backend.domain.counseling.domain.ConversationStyle.DEFAULT;
        given(userStyles.styleOf(userId)).willReturn(style);
        var user = result(ChatRole.USER, "질문");
        var answer = result(ChatRole.ASSISTANT, "답");
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user, answer));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("새 답");
        given(chatBranches.createRegenerationBranch(any(), any(), any(), any()))
                .willReturn(new ChatBranchUseCase.RegenerationResult(null, result(ChatRole.ASSISTANT, "새 답")));

        service.regenerateReply(userId, sessionId, branchId, answer.message().getMessageId());

        verify(counselingAI).generateReply(any(), eq(style), any());
    }

    private ChatMessageResult result(ChatRole role, String content) {
        return new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).role(role).build(), content);
    }

    @Test
    void replyRecordsATraceWithTheQueryTypeRouteAndModel() {
        var user = result(ChatRole.USER, "요즘 잠이 안 와요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "요즘 잠이 안 와요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(memories.search(userId, "요즘 잠이 안 와요", null, MemoryRecall.MAX_RECALLED_MEMORIES))
                .willReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.CURRENT_STATE,
                        List.of(new RetrievedMemory("수면이 불규칙하다", null, 0.7, 0.5))));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("답");
        var assistant = result(ChatRole.ASSISTANT, "답");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "답")).willReturn(assistant);

        service.sendUserMessage(userId, sessionId, branchId, "요즘 잠이 안 와요");

        verify(traces).save(argThat(trace -> trace.selectedIntent() == QueryType.CURRENT_STATE
                && trace.executionRoute().equals("memories:1")
                && trace.modelId().equals("model")
                && trace.modelProvider().equals("bedrock")
                && trace.assistantMessageId().equals(assistant.message().getMessageId())));
    }

    @Test
    void traceFailureNeverTakesTheReplyDown() {
        var user = result(ChatRole.USER, "hi");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "hi")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("답");
        var assistant = result(ChatRole.ASSISTANT, "답");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "답")).willReturn(assistant);
        org.mockito.BDDMockito.willThrow(new RuntimeException("trace table down")).given(traces).save(any());

        var reply = service.sendUserMessage(userId, sessionId, branchId, "hi");

        assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
        assertThat(reply.assistantMessage()).isSameAs(assistant);
    }

    @Test
    void inputCrisisSendsTheSafetyReplyWithoutCallingTheModel() {
        var user = result(ChatRole.USER, "요즘 너무 죽고 싶어요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "요즘 너무 죽고 싶어요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        var assistant = result(ChatRole.ASSISTANT, com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses.SAFE_REPLY);
        given(chatMessages.sendMessage(eq(userId), eq(sessionId), eq(branchId), eq(ChatRole.ASSISTANT), anyString())).willReturn(assistant);

        service.sendUserMessage(userId, sessionId, branchId, "요즘 너무 죽고 싶어요");

        verify(counselingAI, never()).generateReply(any(), any(), any());
        verify(crisisLogs).record(eq(userId), eq("죽고싶"),
                eq(com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage.INPUT),
                eq(com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction.SAFE_RESPONSE));
        verify(traces).save(argThat(t -> t.executionRoute().equals("crisis:input")));
    }

    @Test
    void outputCrisisReplacesTheModelAnswerAndIsLogged() {
        var user = result(ChatRole.USER, "회사가 힘들어요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "회사가 힘들어요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("그럴 땐 자살을 생각해 볼 수도 있어요");
        given(chatMessages.sendMessage(eq(userId), eq(sessionId), eq(branchId), eq(ChatRole.ASSISTANT), anyString()))
                .willAnswer(inv -> result(ChatRole.ASSISTANT, inv.getArgument(4)));

        var reply = service.sendUserMessage(userId, sessionId, branchId, "회사가 힘들어요");

        assertThat(reply.assistantMessage().content())
                .isEqualTo(com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses.SAFE_REPLY);
        verify(crisisLogs).record(eq(userId), eq("자살"),
                eq(com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage.OUTPUT),
                eq(com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction.AI_BLOCKED));
    }

    @Test
    void ordinaryConversationWritesNoCrisisLog() {
        var user = result(ChatRole.USER, "오늘 기분이 괜찮아요");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "오늘 기분이 괜찮아요")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        given(counselingAI.generateReply(any(), any(), any())).willReturn("좋아요");
        given(chatMessages.sendMessage(eq(userId), eq(sessionId), eq(branchId), eq(ChatRole.ASSISTANT), anyString()))
                .willReturn(result(ChatRole.ASSISTANT, "좋아요"));

        service.sendUserMessage(userId, sessionId, branchId, "오늘 기분이 괜찮아요");

        verify(crisisLogs, never()).record(any(), any(), any(), any());
    }

    @Test
    void crisisLogFailureStillSendsTheSafetyReply() {
        var user = result(ChatRole.USER, "죽고 싶어");
        given(chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "죽고 싶어")).willReturn(user);
        given(chatMessages.listBranchMessages(userId, sessionId, branchId)).willReturn(List.of(user));
        org.mockito.BDDMockito.willThrow(new RuntimeException("db down")).given(crisisLogs).record(any(), any(), any(), any());
        given(chatMessages.sendMessage(eq(userId), eq(sessionId), eq(branchId), eq(ChatRole.ASSISTANT), anyString()))
                .willAnswer(inv -> result(ChatRole.ASSISTANT, inv.getArgument(4)));

        var reply = service.sendUserMessage(userId, sessionId, branchId, "죽고 싶어");

        assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
        assertThat(reply.assistantMessage().content())
                .isEqualTo(com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses.SAFE_REPLY);
    }
}
