package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.MessageFeedbackUseCase;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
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
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = CounselingMessageFeedbackController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "spring.jackson.property-naming-strategy=SNAKE_CASE")
class CounselingMessageFeedbackControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mvc;
    @MockitoBean MessageFeedbackUseCase feedbacks;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID messageId = UUID.randomUUID();
    final String base = "/v1/counseling-sessions/" + sessionId + "/messages/" + messageId + "/feedback";

    private CustomUserDetails principal() {
        return new CustomUserDetails(userId, "USER");
    }

    private MessageFeedback feedback() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 9, 10, 0);
        return new MessageFeedback(UUID.randomUUID(), messageId, FeedbackRating.BAD,
                List.of(FeedbackReason.CONTEXT_MISSED), "앞 얘기를 잊었어요", now, now);
    }

    @Test
    void putSavesFeedbackAndReturnsIt() throws Exception {
        given(feedbacks.save(any(), any(), any(), any(), anyList(), anyString())).willReturn(feedback());

        mvc.perform(put(base).with(user(principal())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"BAD\",\"reason_tags\":[\"CONTEXT_MISSED\"],\"text\":\"앞 얘기를 잊었어요\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value("BAD"))
                .andExpect(jsonPath("$.reason_tags[0]").value("CONTEXT_MISSED"));
    }

    @Test
    void putWithoutRatingIsRejectedBeforeTheService() throws Exception {
        mvc.perform(put(base).with(user(principal())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason_tags\":[]}"))
                .andExpect(status().isBadRequest());

        verify(feedbacks, never()).save(any(), any(), any(), any(), any(), any());
    }

    @Test
    void putWithAnUnknownReasonIsRejected() throws Exception {
        mvc.perform(put(base).with(user(principal())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"BAD\",\"reason_tags\":[\"NOT_A_REASON\"]}"))
                .andExpect(status().isBadRequest());

        verify(feedbacks, never()).save(any(), any(), any(), any(), any(), any());
    }

    @Test
    void getReturnsTheStoredFeedback() throws Exception {
        given(feedbacks.find(userId, sessionId, messageId)).willReturn(Optional.of(feedback()));

        mvc.perform(get(base).with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value("BAD"));
    }

    @Test
    void getWithoutFeedbackIsNotFound() throws Exception {
        given(feedbacks.find(userId, sessionId, messageId)).willReturn(Optional.empty());

        mvc.perform(get(base).with(user(principal())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mvc.perform(delete(base).with(user(principal())))
                .andExpect(status().isNoContent());

        verify(feedbacks).delete(userId, sessionId, messageId);
    }

    @Test
    void serviceNotFoundIsPassedThroughAsNotFound() throws Exception {
        given(feedbacks.find(userId, sessionId, messageId))
                .willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        mvc.perform(get(base).with(user(principal())))
                .andExpect(status().isNotFound());
    }
}
