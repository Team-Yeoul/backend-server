package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.ChatSideThreadUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.CreateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatReply;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatSaveMode;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatSaveResult;
import com.example.metame_backend.domain.counseling.application.port.in.UpdateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 1단계 상담 기능의 HTTP 계약(상태 코드, 필드 이름, 검증, 오류 매핑)을 검증한다.
 * 유스케이스는 목으로 두고, 서비스 로직은 서비스 단위 테스트가 검증한다.
 */
@WebMvcTest(controllers = {
        CounselingBranchController.class, CounselingMessageController.class,
        CounselingSideThreadController.class, CounselingTempChatController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "spring.jackson.property-naming-strategy=SNAKE_CASE")
class CounselingFeatureControllersTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mvc;
    @MockitoBean ChatBranchUseCase chatBranches;
    @MockitoBean ChatSideThreadUseCase sideThreads;
    @MockitoBean TempChatUseCase tempChats;
    @MockitoBean SendChatMessageUseCase sendMessage;
    @MockitoBean GenerateCounselingReplyUseCase replies;
    @MockitoBean GetChatSessionUseCase getSession;
    @MockitoBean CreateChatSessionUseCase createSession;
    @MockitoBean UpdateChatSessionUseCase updateSession;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final UUID messageId = UUID.randomUUID();
    final UUID tempId = UUID.randomUUID();
    final String base = "/v1/counseling-sessions/" + sessionId;

    private CustomUserDetails principal() {
        return new CustomUserDetails(userId, "USER");
    }

    private ChatBranch branch(UUID id, UUID parent, UUID fork) {
        return ChatBranch.builder().branchId(id).sessionId(sessionId).parentBranchId(parent).forkMessageId(fork)
                .createdAt(LocalDateTime.of(2026, 10, 20, 10, 0)).build();
    }

    private ChatMessageResult message(UUID branch, ChatRole role, String content) {
        return new ChatMessageResult(ChatMessage.builder().messageId(messageId).sessionId(sessionId).branchId(branch)
                .role(role).activeRevisionId(UUID.randomUUID()).createdAt(LocalDateTime.of(2026, 10, 20, 10, 0)).build(), content);
    }

    // ---------- 브랜치 ----------

    @Nested
    class Branches {

        @Test
        void createBranchReturns201WithForkAndParent() throws Exception {
            UUID fork = UUID.randomUUID();
            given(chatBranches.createBranch(userId, sessionId, fork)).willReturn(branch(UUID.randomUUID(), branchId, fork));

            mvc.perform(post(base + "/branches").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fork_message_id\":\"" + fork + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.parent_branch_id").value(branchId.toString()))
                    .andExpect(jsonPath("$.fork_message_id").value(fork.toString()));
        }

        @Test
        void createBranchWithoutForkMessageIsBadRequestAndNothingIsCreated() throws Exception {
            mvc.perform(post(base + "/branches").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
            verify(chatBranches, never()).createBranch(any(), any(), any());
        }

        @Test
        void branchLimitIsReportedAs409WithCode() throws Exception {
            UUID fork = UUID.randomUUID();
            given(chatBranches.createBranch(userId, sessionId, fork))
                    .willThrow(new BusinessException(ErrorCode.COUNSELING_LIMIT_EXCEEDED));

            mvc.perform(post(base + "/branches").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fork_message_id\":\"" + fork + "\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("COUNSELING_LIMIT_EXCEEDED"));
        }

        @Test
        void listBranchesReturnsArray() throws Exception {
            given(chatBranches.listBranches(userId, sessionId)).willReturn(List.of(
                    branch(branchId, null, null), branch(UUID.randomUUID(), branchId, messageId)));

            mvc.perform(get(base + "/branches").with(user(principal())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));
        }

        @Test
        void activateReturns204AndCallsService() throws Exception {
            mvc.perform(put(base + "/branches/" + branchId + "/activate").with(user(principal())))
                    .andExpect(status().isNoContent());
            verify(chatBranches).activateBranch(userId, sessionId, branchId);
        }

        @Test
        void activatingForeignBranchIsForbidden() throws Exception {
            org.mockito.BDDMockito.willThrow(new BusinessException(ErrorCode.FORBIDDEN))
                    .given(chatBranches).activateBranch(userId, sessionId, branchId);

            mvc.perform(put(base + "/branches/" + branchId + "/activate").with(user(principal())))
                    .andExpect(status().isForbidden());
        }
    }

    // ---------- 재생성 / 메시지 수정 ----------

    @Nested
    class MessagesAndRegeneration {

        @Test
        void regenerateReturns201WithTheNewBranchOnTheReply() throws Exception {
            UUID newBranch = UUID.randomUUID();
            given(replies.regenerateReply(userId, sessionId, branchId, messageId))
                    .willReturn(message(newBranch, ChatRole.ASSISTANT, "새 답변"));

            mvc.perform(post(base + "/messages/" + messageId + "/regenerate").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"branch_id\":\"" + branchId + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.branch_id").value(newBranch.toString()))
                    .andExpect(jsonPath("$.content").value("새 답변"));
        }

        @Test
        void regenerateWithoutBranchIdIsBadRequest() throws Exception {
            mvc.perform(post(base + "/messages/" + messageId + "/regenerate").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
            verify(replies, never()).regenerateReply(any(), any(), any(), any());
        }

        @Test
        void regenerateOfUserMessageIsBadRequest() throws Exception {
            given(replies.regenerateReply(userId, sessionId, branchId, messageId))
                    .willThrow(new BusinessException(ErrorCode.INVALID_REQUEST));

            mvc.perform(post(base + "/messages/" + messageId + "/regenerate").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"branch_id\":\"" + branchId + "\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void regenerateAiFailureIs500WithLlmCode() throws Exception {
            given(replies.regenerateReply(userId, sessionId, branchId, messageId))
                    .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

            mvc.perform(post(base + "/messages/" + messageId + "/regenerate").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"branch_id\":\"" + branchId + "\"}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("EXTERNAL_LLM_FAILED"));
        }

        @Test
        void reviseReturns200WithUpdatedContent() throws Exception {
            given(sendMessage.reviseMessage(userId, sessionId, messageId, "고친 내용"))
                    .willReturn(message(branchId, ChatRole.USER, "고친 내용"));

            mvc.perform(put(base + "/messages/" + messageId).with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"고친 내용\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").value("고친 내용"));
        }

        @Test
        void reviseContentLengthBoundary_4000OkAnd4001BadRequest() throws Exception {
            given(sendMessage.reviseMessage(any(), any(), any(), anyString()))
                    .willReturn(message(branchId, ChatRole.USER, "x"));

            mvc.perform(put(base + "/messages/" + messageId).with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"" + "가".repeat(4000) + "\"}"))
                    .andExpect(status().isOk());

            mvc.perform(put(base + "/messages/" + messageId).with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"" + "가".repeat(4001) + "\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void reviseBlankContentIsBadRequest() throws Exception {
            mvc.perform(put(base + "/messages/" + messageId).with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"   \"}"))
                    .andExpect(status().isBadRequest());
            verify(sendMessage, never()).reviseMessage(any(), any(), any(), any());
        }

        @Test
        void sendMessageRejectsOverlongContentBeforeService() throws Exception {
            mvc.perform(post(base + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"branch_id\":\"" + branchId + "\",\"role\":\"USER\",\"content\":\"" + "가".repeat(4001) + "\"}"))
                    .andExpect(status().isBadRequest());
            verify(replies, never()).sendUserMessage(any(), any(), any(), any());
        }
    }

    // ---------- 사이드 스레드 ----------

    @Nested
    class SideThreads {

        @Test
        void createSideThreadReturns201() throws Exception {
            UUID anchor = UUID.randomUUID();
            given(sideThreads.createSideThread(userId, sessionId, branchId, anchor)).willReturn(ChatSideThread.builder()
                    .sideThreadId(tempId).sessionId(sessionId).branchId(branchId).anchorMessageId(anchor)
                    .createdAt(LocalDateTime.now()).build());

            mvc.perform(post(base + "/branches/" + branchId + "/side-threads").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"anchor_message_id\":\"" + anchor + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.side_thread_id").value(tempId.toString()))
                    .andExpect(jsonPath("$.anchor_message_id").value(anchor.toString()));
        }

        @Test
        void createSideThreadWithoutAnchorIsBadRequest() throws Exception {
            mvc.perform(post(base + "/branches/" + branchId + "/side-threads").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void sideThreadPerBranchLimitIs409() throws Exception {
            given(sideThreads.createSideThread(any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.COUNSELING_LIMIT_EXCEEDED));

            mvc.perform(post(base + "/branches/" + branchId + "/side-threads").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"anchor_message_id\":\"" + UUID.randomUUID() + "\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        void listThreadMessagesReturnsArray() throws Exception {
            given(sideThreads.listMessages(userId, sessionId, tempId))
                    .willReturn(List.of(message(branchId, ChatRole.USER, "t1")));

            mvc.perform(get(base + "/side-threads/" + tempId + "/messages").with(user(principal())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.messages.length()").value(1));
        }

        @Test
        void sendThreadMessageReturns201WithReplyStatus() throws Exception {
            given(sideThreads.sendUserMessage(userId, sessionId, tempId, "질문"))
                    .willReturn(new ReplyResult(message(branchId, ChatRole.USER, "질문"),
                            message(branchId, ChatRole.ASSISTANT, "답"), ReplyStatus.CREATED));

            mvc.perform(post(base + "/side-threads/" + tempId + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"질문\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.reply_status").value("CREATED"));
        }

        @Test
        void sendThreadMessageBlankIsBadRequest() throws Exception {
            mvc.perform(post(base + "/side-threads/" + tempId + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\" \"}"))
                    .andExpect(status().isBadRequest());
            verify(sideThreads, never()).sendUserMessage(any(), any(), any(), any());
        }

        @Test
        void unknownThreadIs404() throws Exception {
            given(sideThreads.listMessages(userId, sessionId, tempId))
                    .willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

            mvc.perform(get(base + "/side-threads/" + tempId + "/messages").with(user(principal())))
                    .andExpect(status().isNotFound());
        }
    }

    // ---------- 임시 채팅 ----------

    @Nested
    class TempChats {

        private TempChatThread thread() {
            return new TempChatThread(tempId, userId, sessionId, branchId, messageId,
                    List.of(new TempChatThread.Turn(ChatRole.USER, "q")), LocalDateTime.of(2026, 10, 20, 10, 0));
        }

        @Test
        void startReturns201WithTempId() throws Exception {
            given(tempChats.start(userId, sessionId, branchId, messageId)).willReturn(thread());

            mvc.perform(post(base + "/branches/" + branchId + "/temp-chats").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"anchor_message_id\":\"" + messageId + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.temp_chat_id").value(tempId.toString()))
                    .andExpect(jsonPath("$.turns[0].role").value("USER"));
        }

        @Test
        void startOverLimitIs409() throws Exception {
            given(tempChats.start(any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.COUNSELING_LIMIT_EXCEEDED));

            mvc.perform(post(base + "/branches/" + branchId + "/temp-chats").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"anchor_message_id\":\"" + messageId + "\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("COUNSELING_LIMIT_EXCEEDED"));
        }

        @Test
        void getExpiredTempChatIs404() throws Exception {
            given(tempChats.get(userId, sessionId, tempId))
                    .willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

            mvc.perform(get(base + "/temp-chats/" + tempId).with(user(principal())))
                    .andExpect(status().isNotFound());
        }

        @Test
        void sendReturns201WithReplyStatus() throws Exception {
            given(tempChats.sendUserMessage(userId, sessionId, tempId, "질문")).willReturn(new TempChatReply(
                    new TempChatThread.Turn(ChatRole.USER, "질문"),
                    new TempChatThread.Turn(ChatRole.ASSISTANT, "답"), ReplyStatus.CREATED));

            mvc.perform(post(base + "/temp-chats/" + tempId + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"질문\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.reply_status").value("CREATED"))
                    .andExpect(jsonPath("$.assistant_message.content").value("답"));
        }

        @Test
        void sendFailureKeepsUserMessageWithNullAssistant() throws Exception {
            given(tempChats.sendUserMessage(userId, sessionId, tempId, "질문")).willReturn(new TempChatReply(
                    new TempChatThread.Turn(ChatRole.USER, "질문"), null, ReplyStatus.FAILED));

            mvc.perform(post(base + "/temp-chats/" + tempId + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"질문\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.reply_status").value("FAILED"))
                    .andExpect(jsonPath("$.user_message.content").value("질문"));
        }

        @Test
        void busyLockIs409WithBusyCode() throws Exception {
            given(tempChats.sendUserMessage(any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.COUNSELING_BUSY));

            mvc.perform(post(base + "/temp-chats/" + tempId + "/messages").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"질문\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("COUNSELING_BUSY"));
        }

        @Test
        void discardReturns204() throws Exception {
            mvc.perform(delete(base + "/temp-chats/" + tempId).with(user(principal())))
                    .andExpect(status().isNoContent());
            verify(tempChats).discard(userId, sessionId, tempId);
        }

        @Test
        void saveNewBranchReturns201WithBranchId() throws Exception {
            UUID newBranch = UUID.randomUUID();
            given(tempChats.save(userId, sessionId, tempId, TempChatSaveMode.NEW_BRANCH))
                    .willReturn(new TempChatSaveResult(TempChatSaveMode.NEW_BRANCH, newBranch, null));

            mvc.perform(post(base + "/temp-chats/" + tempId + "/save").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"NEW_BRANCH\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.mode").value("NEW_BRANCH"))
                    .andExpect(jsonPath("$.branch_id").value(newBranch.toString()));
        }

        @Test
        void saveSideThreadReturns201WithThreadId() throws Exception {
            UUID thread = UUID.randomUUID();
            given(tempChats.save(userId, sessionId, tempId, TempChatSaveMode.SIDE_THREAD))
                    .willReturn(new TempChatSaveResult(TempChatSaveMode.SIDE_THREAD, branchId, thread));

            mvc.perform(post(base + "/temp-chats/" + tempId + "/save").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"SIDE_THREAD\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.side_thread_id").value(thread.toString()));
        }

        @Test
        void unknownSaveModeIsBadRequest() throws Exception {
            mvc.perform(post(base + "/temp-chats/" + tempId + "/save").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"BOGUS\"}"))
                    .andExpect(status().isBadRequest());
            verify(tempChats, never()).save(any(), any(), any(), any());
        }

        @Test
        void missingSaveModeIsBadRequest() throws Exception {
            mvc.perform(post(base + "/temp-chats/" + tempId + "/save").with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mvc.perform(get(base + "/branches")).andExpect(status().isUnauthorized());
    }
}
