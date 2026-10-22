package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.presentation.dto.response.FirstCogniResponse;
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

import java.util.List;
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
                    .willReturn(new OnboardingResultResponse(
                            java.math.BigDecimal.valueOf(12), "나는 코딩으로 성장하는 사람이다.", firstCogni()));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"my_one_sentence\":\"나는 성장하는 사람이다 정말로\",\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accuracy_percent").value(12))
                    .andExpect(jsonPath("$.ai_first_sentence").exists())
                    .andExpect(jsonPath("$.first_cogni.monster_code").value("SELF_BLAME"))
                    .andExpect(jsonPath("$.first_cogni.features[0]").value("특징 A"));
        }

        @Test
        @DisplayName("한 문장 없이 나머지 답변만 보내도 제출할 수 있다")
        void withoutOneSentence_returns200() throws Exception {
            given(onboardingUseCase.submitOnboarding(any(), any()))
                    .willReturn(new OnboardingResultResponse(
                            java.math.BigDecimal.valueOf(12), "나는 코딩으로 성장하는 사람이다.", firstCogni()));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("한 문장이 201자이면 400을 반환한다")
        void oneSentenceOver200_returns400() throws Exception {
            String longSentence = "가".repeat(201);

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"my_one_sentence\":\"" + longSentence + "\",\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("필수 항목이 빈 문자열이면 400을 반환한다")
        void blankRequiredField_returns400() throws Exception {
            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"self_strength\":\"\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("필수 항목 favorite_thing이 없으면 400을 반환한다")
        void missingRequiredField_returns400() throws Exception {
            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\"}")
                            .with(user(testUser)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("필수 항목이 200자를 넘으면 400을 반환한다")
        void requiredFieldOver200_returns400() throws Exception {
            String tooLong = "가".repeat(201);

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"self_strength\":\"" + tooLong + "\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
                            .with(user(testUser)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("answers를 보내도 요청이 받아들여진다")
        void withAnswers_returns200() throws Exception {
            given(onboardingUseCase.submitOnboarding(any(), any()))
                    .willReturn(new OnboardingResultResponse(
                            java.math.BigDecimal.valueOf(12), "나는 코딩으로 성장하는 사람이다.", firstCogni()));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\",\"answers\":{\"q_1\":\"답\",\"q_2\":[\"a\",\"b\"],\"q_3\":3}}")
                            .with(user(testUser)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("이미 온보딩한 사용자는 409를 반환한다")
        void alreadySubmitted_returns409() throws Exception {
            given(onboardingUseCase.submitOnboarding(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.ONBOARDING_ALREADY_SUBMITTED));

            mockMvc.perform(post("/v1/onboarding")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"my_one_sentence\":\"나는 성장하는 사람이다 정말로\",\"self_strength\":\"문제해결력\",\"others_feedback\":\"침착하다\",\"favorite_thing\":\"코딩\"}")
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
                    .willReturn(new OnboardingResultResponse(
                            java.math.BigDecimal.valueOf(45), "나는 성장하는 사람이다.", firstCogni()));

            mockMvc.perform(get("/v1/onboarding/result")
                            .with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accuracy_percent").value(45))
                    .andExpect(jsonPath("$.first_cogni.monster_id").exists());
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

    private static FirstCogniResponse firstCogni() {
        return new FirstCogniResponse(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "SELF_BLAME",
                "자책러",
                "같은 실수를 반복해서 떠올리며 스스로를 비판하는 순간이 많았습니다.",
                "COGNITIVE",
                "https://cdn.metame.app/monsters/self_blame.png",
                List.of("특징 A", "특징 B"));
    }
}
