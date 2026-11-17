package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryCorrectionUseCase;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = MemoryController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "spring.jackson.property-naming-strategy=SNAKE_CASE")
class MemoryControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mvc;
    @MockitoBean MemoryCorrectionUseCase memory;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    final UUID userId = UUID.randomUUID();
    final UUID insightId = UUID.randomUUID();
    final String base = "/v1/memory/insights";

    private CustomUserDetails principal() {
        return new CustomUserDetails(userId, "USER");
    }

    private MemoryCorrectionUseCase.InsightView view(String content) {
        return new MemoryCorrectionUseCase.InsightView(insightId, InsightType.PATTERN, content, InsightStatus.ACTIVE,
                0.7, 0.5, 1.0, 2, LocalDateTime.of(2026, 11, 9, 10, 0));
    }

    @Test
    void listReturnsTheUsersActiveMemories() throws Exception {
        given(memory.listInsights(userId)).willReturn(List.of(view("주말에 몰아서 한다")));

        mvc.perform(get(base).with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("주말에 몰아서 한다"))
                .andExpect(jsonPath("$[0].evidence_count").value(2))
                .andExpect(jsonPath("$[0].currentness").value(1.0));
    }

    @Test
    void confirmReturnsTheRefreshedMemory() throws Exception {
        given(memory.confirm(userId, insightId)).willReturn(view("확인됨"));

        mvc.perform(post(base + "/" + insightId + "/confirm").with(user(principal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("확인됨"));
    }

    @Test
    void correctionReturns201WithTheReplacement() throws Exception {
        given(memory.correct(userId, insightId, "고친 내용")).willReturn(view("고친 내용"));

        mvc.perform(put(base + "/" + insightId).with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"고친 내용\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("고친 내용"));
    }

    @Test
    void blankCorrectionIsBadRequestAndNeverReachesTheService() throws Exception {
        mvc.perform(put(base + "/" + insightId).with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verify(memory, never()).correct(any(), any(), anyString());
    }

    @Test
    void overlongCorrectionIsBadRequest() throws Exception {
        mvc.perform(put(base + "/" + insightId).with(user(principal()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"" + "가".repeat(4001) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void retractAndDeleteReturn204() throws Exception {
        mvc.perform(post(base + "/" + insightId + "/retract").with(user(principal())))
                .andExpect(status().isNoContent());
        mvc.perform(delete(base + "/" + insightId).with(user(principal())))
                .andExpect(status().isNoContent());
        verify(memory).retract(userId, insightId);
        verify(memory).delete(userId, insightId);
    }

    @Test
    void otherUsersMemoryLooksNotFound() throws Exception {
        given(memory.confirm(userId, insightId)).willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        mvc.perform(post(base + "/" + insightId + "/confirm").with(user(principal())))
                .andExpect(status().isNotFound());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(base)).andExpect(status().isUnauthorized());
    }
}
