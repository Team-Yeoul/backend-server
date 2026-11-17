package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogBettingUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogBettingDto;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogBettingResponse;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = MetacogBettingController.class)
@DisplayName("MetacogBettingController 단위 테스트")
class MetacogBettingControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean MetacogBettingUseCase metacogBettingUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private MetacogBettingResponse mockCreatedResponse(UUID triggerId, int bettingCoin) {
        return new MetacogBettingResponse(new MetacogBettingDto(
                UUID.randomUUID(), triggerId, bettingCoin, null, null, null, LocalDateTime.now()));
    }

    private MetacogBettingResponse mockResultResponse(UUID bettingId, UUID triggerId, int bettingCoin,
                                                        double errorMargin, boolean isBankrupt, int rewardCoin) {
        return new MetacogBettingResponse(new MetacogBettingDto(
                bettingId, triggerId, bettingCoin, errorMargin, isBankrupt, rewardCoin, LocalDateTime.now()));
    }

    @Nested
    @DisplayName("POST /v1/metacog-bettings")
    class CreateMetacogBetting {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 베팅을 반환한다")
        void success() throws Exception {
            UUID triggerId = UUID.randomUUID();
            given(metacogBettingUseCase.createMetacogBetting(any(), any()))
                    .willReturn(mockCreatedResponse(triggerId, 100));

            mockMvc.perform(post("/v1/metacog-bettings")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"trigger_id\":\"" + triggerId + "\",\"betting_coin\":100}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.betting.trigger_id").value(triggerId.toString()))
                    .andExpect(jsonPath("$.betting.betting_coin").value(100));
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 404를 반환한다")
        void triggerNotFound_returns404() throws Exception {
            given(metacogBettingUseCase.createMetacogBetting(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

            mockMvc.perform(post("/v1/metacog-bettings")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"trigger_id\":\"" + UUID.randomUUID() + "\",\"betting_coin\":100}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("METACOG_TRIGGER_NOT_FOUND"));
        }

        @Test
        @DisplayName("배팅 코인이 유효 범위를 벗어나면 400을 반환한다")
        void invalidBettingCoin_returns400() throws Exception {
            mockMvc.perform(post("/v1/metacog-bettings")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"trigger_id\":\"" + UUID.randomUUID() + "\",\"betting_coin\":0}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("인증되지 않은 요청이면 401을 반환한다")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(post("/v1/metacog-bettings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"trigger_id\":\"" + UUID.randomUUID() + "\",\"betting_coin\":100}"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PATCH /v1/metacog-bettings/{bettingId}/result")
    class SubmitMetacogBettingResult {

        @Test
        @DisplayName("정상 요청 시 200과 베팅 결과를 반환한다")
        void success() throws Exception {
            UUID bettingId = UUID.randomUUID();
            UUID triggerId = UUID.randomUUID();
            given(metacogBettingUseCase.submitMetacogBettingResult(any(), eq(bettingId), any()))
                    .willReturn(mockResultResponse(bettingId, triggerId, 100, 5.0, false, 150));

            mockMvc.perform(patch("/v1/metacog-bettings/{bettingId}/result", bettingId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"actual_score\":85.0,\"actual_time_min\":65.0,\"actual_satisfaction\":75.0}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.betting.error_margin").value(5.0))
                    .andExpect(jsonPath("$.betting.is_bankrupt").value(false))
                    .andExpect(jsonPath("$.betting.reward_coin").value(150));
        }

        @Test
        @DisplayName("존재하지 않는 베팅이면 404를 반환한다")
        void bettingNotFound_returns404() throws Exception {
            given(metacogBettingUseCase.submitMetacogBettingResult(any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.METACOG_BETTING_NOT_FOUND));

            mockMvc.perform(patch("/v1/metacog-bettings/{bettingId}/result", UUID.randomUUID())
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"actual_score\":85.0,\"actual_time_min\":65.0,\"actual_satisfaction\":75.0}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("METACOG_BETTING_NOT_FOUND"));
        }

        @Test
        @DisplayName("요청 값이 유효 범위를 벗어나면 400을 반환한다")
        void invalidRequest_returns400() throws Exception {
            mockMvc.perform(patch("/v1/metacog-bettings/{bettingId}/result", UUID.randomUUID())
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"actual_score\":150.0,\"actual_time_min\":65.0,\"actual_satisfaction\":75.0}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("인증되지 않은 요청이면 401을 반환한다")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(patch("/v1/metacog-bettings/{bettingId}/result", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"actual_score\":85.0,\"actual_time_min\":65.0,\"actual_satisfaction\":75.0}"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
