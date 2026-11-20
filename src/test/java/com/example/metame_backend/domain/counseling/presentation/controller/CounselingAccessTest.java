package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.service.ChatMessageService;
import com.example.metame_backend.domain.counseling.application.service.ChatSessionService;
import com.example.metame_backend.domain.counseling.application.service.CounselingReplyService;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.domain.counseling.domain.*;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {CounselingMessageController.class, CounselingSessionController.class})
@Import({SecurityConfig.class, ChatMessageService.class, ChatSessionService.class, CounselingReplyService.class, com.example.metame_backend.domain.counseling.application.service.CrisisGate.class})
@TestPropertySource(properties = "spring.jackson.property-naming-strategy=SNAKE_CASE")
class CounselingAccessTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;

    @Autowired MockMvc mvc;
    @MockitoBean ChatSessionRepositoryPort sessions;
    @MockitoBean ChatBranchRepositoryPort branches;
    @MockitoBean ChatMessageRepositoryPort messages;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;
    @MockitoBean CounselingAIPort counselingAI;
    @MockitoBean UserStylePort userStyles;
    @MockitoBean MemoryRetrievalUseCase memories;
    @MockitoBean com.example.metame_backend.domain.counseling.application.port.out.OutboxPort outbox;
    @MockitoBean com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort crisisLogs;
    @MockitoBean com.example.metame_backend.domain.counseling.application.port.out.ResponseTraceStorePort responseTraces;
    @MockitoBean ChatBranchUseCase chatBranches;
    @MockitoBean MemoryBatchUseCase memoryBatches;

    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final String path = "/v1/counseling-sessions/" + sessionId + "/messages";

    @ParameterizedTest
    @ValueSource(strings = {"branch_id", "branchId"})
    void savesAndReturnsContentWithBothBranchSpellings(String field) throws Exception {
        ownSession();
        ownBranch();
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"" + field + "\":\"" + branchId + "\",\"role\":\"USER\",\"content\":\"hello\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("hello"))
                .andExpect(jsonPath("$.branch_id").value(branchId.toString()));
        verify(messages).saveRevision(any());
    }

    @Test
    void userMessageKeepsSavedWhenAiReplyFails() throws Exception {
        ownSession();
        ownBranch();
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        UUID historyMessageId = UUID.randomUUID();
        UUID historyRevisionId = UUID.randomUUID();
        given(messages.findByBranchId(branchId)).willReturn(List.of(ChatMessage.builder()
                .messageId(historyMessageId).sessionId(sessionId).branchId(branchId).role(ChatRole.USER)
                .activeRevisionId(historyRevisionId).createdAt(LocalDateTime.now()).build()));
        given(messages.findRevisionsByIds(List.of(historyRevisionId))).willReturn(List.of(MessageRevision.builder()
                .revisionId(historyRevisionId).messageId(historyMessageId).content("hello").build()));
        given(counselingAI.generateReply(any(), any(), any())).willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body("USER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("hello"))
                .andExpect(jsonPath("$.reply_status").value("FAILED"))
                .andExpect(jsonPath("$.assistant_message").isEmpty());
        verify(counselingAI).generateReply(eq(List.of(new CounselingAIPort.Turn(ChatRole.USER, "hello"))), any(), any());
    }

    @Test
    void generateReplyFalseSkipsAi() throws Exception {
        ownSession();
        ownBranch();
        given(messages.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branch_id\":\"" + branchId + "\",\"role\":\"USER\",\"content\":\"hi\",\"generate_reply\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reply_status").value("NOT_REQUESTED"));
        verifyNoInteractions(counselingAI);
    }

    @Test
    void returnsActiveRevisionContentInHistory() throws Exception {
        ownSession();
        ownBranch();
        UUID messageId = UUID.randomUUID();
        UUID revisionId = UUID.randomUUID();
        given(messages.findByBranchId(branchId)).willReturn(List.of(ChatMessage.builder()
                .messageId(messageId).sessionId(sessionId).branchId(branchId).role(ChatRole.USER)
                .activeRevisionId(revisionId).createdAt(LocalDateTime.now()).build()));
        given(messages.findRevisionsByIds(List.of(revisionId))).willReturn(List.of(MessageRevision.builder()
                .revisionId(revisionId).messageId(messageId).content("updated text").build()));

        mvc.perform(get(path).param("branchId", branchId.toString())
                        .with(user(new CustomUserDetails(userId, "USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].content").value("updated text"));
    }

    @Test
    void returnsSelectedGenerationContent() throws Exception {
        ownSession();
        ownBranch();
        UUID messageId = UUID.randomUUID();
        UUID generationId = UUID.randomUUID();
        given(messages.findByBranchId(branchId)).willReturn(List.of(ChatMessage.builder()
                .messageId(messageId).sessionId(sessionId).branchId(branchId).role(ChatRole.ASSISTANT)
                .selectedGenerationId(generationId).createdAt(LocalDateTime.now()).build()));
        given(messages.findGenerationsByIds(List.of(generationId))).willReturn(List.of(MessageGeneration.builder()
                .generationId(generationId).messageId(messageId).content("selected answer").build()));
        mvc.perform(get(path).param("branchId", branchId.toString())
                        .with(user(new CustomUserDetails(userId, "USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].content").value("selected answer"));
    }

    @Test
    void rejectsOtherUsersSessionForReadingAndWriting() throws Exception {
        given(sessions.findById(sessionId)).willReturn(Optional.of(ChatSession.builder()
                .sessionId(sessionId).userId(UUID.randomUUID()).build()));
        mvc.perform(get(path).param("branchId", branchId.toString())
                        .with(user(new CustomUserDetails(userId, "USER"))))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v1/counseling-sessions/" + sessionId)
                        .with(user(new CustomUserDetails(userId, "USER"))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(messages, branches);
    }

    @Test
    void rejectsBranchFromAnotherSessionForReadingAndWriting() throws Exception {
        ownSession();
        given(branches.findById(branchId)).willReturn(Optional.of(ChatBranch.builder()
                .branchId(branchId).sessionId(UUID.randomUUID()).build()));
        mvc.perform(get(path).param("branchId", branchId.toString())
                        .with(user(new CustomUserDetails(userId, "USER"))))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body("USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(messages);
    }

    @Test
    void missingBranchReturns404WithoutWriting() throws Exception {
        ownSession();
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body("USER")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(messages);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYSTEM", "AI", "user", "ASSISTANT"})
    void rejectsInvalidRoleBeforeSaving(String role) throws Exception {
        mvc.perform(post(path).with(user(new CustomUserDetails(userId, "USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body(role)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(messages, sessions, branches);
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(path).param("branchId", branchId.toString()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(messages, sessions, branches);
    }

    private String body(String role) {
        return "{\"branch_id\":\"" + branchId + "\",\"role\":\"" + role + "\",\"content\":\"hello\"}";
    }

    private void ownSession() {
        given(sessions.findById(sessionId)).willReturn(Optional.of(ChatSession.builder()
                .sessionId(sessionId).userId(userId).build()));
    }

    private void ownBranch() {
        given(branches.findById(branchId)).willReturn(Optional.of(ChatBranch.builder()
                .branchId(branchId).sessionId(sessionId).build()));
    }
}
