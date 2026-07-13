package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.metame_backend.global.config.SecurityConfig;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = OnboardingController.class)
@DisplayName("OnboardingController 단위 테스트")
class OnboardingControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean OnboardingUseCase onboardingUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();
    private final CustomUserDetails testUser = new CustomUserDetails(testUserId, "USER");

    @Nested
    @DisplayName("POST /v1/onboarding")
    class SubmitOnboarding {

        @Test
        @DisplayName("정상 온보딩 제출 시 200과 결과를 반환한다")
        void success() throws Exception {
            given(onboardingUseCase.submitOnboarding(any(), any()))
                    .willReturn(new OnboardingResultResponse(java.math.BigDecimal.valueOf(12), "나는 코딩으로 성장하는 사람이다."));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"my_one_sentence\":\"나는 성장하는 사람이다\",\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accuracy_percent").value(12))
                    .andExpect(jsonPath("$.ai_first_sentence").exists());
        }

        @Test
        @DisplayName("이미 온보딩한 사용자는 409를 반환한다")
        void alreadySubmitted_returns409() throws Exception {
            given(onboardingUseCase.submitOnboarding(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.ONBOARDING_ALREADY_SUBMITTED));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"my_one_sentence\":\"나는 성장하는 사람이다\",\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("인증 없이 요청하면 401을 반환한다")
        void noAuth_returns401() throws Exception {
            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /v1/onboarding/result")
    class GetOnboardingResult {

        @Test
        @DisplayName("온보딩 결과를 조회할 수 있다")
        void success() throws Exception {
            given(onboardingUseCase.getOnboardingResult(testUserId))
                    .willReturn(new OnboardingResultResponse(java.math.BigDecimal.valueOf(45), "나는 성장하는 사람이다."));

            mockMvc.perform(get("/v1/onboarding/result")
                            .with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accuracy_percent").value(45));
        }

        @Test
        @DisplayName("온보딩 미완료 사용자는 404를 반환한다")
        void notDone_returns404() throws Exception {
            given(onboardingUseCase.getOnboardingResult(testUserId))
                    .willThrow(new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));

            mockMvc.perform(get("/v1/onboarding/result")
                            .with(user(testUser)))
                    .andExpect(status().isNotFound());
        }
    }
}
