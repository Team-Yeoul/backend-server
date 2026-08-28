package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerDetailResponse;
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

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = MetacogTriggerController.class)
@DisplayName("MetacogTriggerController 단위 테스트")
class MetacogTriggerControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean MetacogTriggerUseCase metacogTriggerUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();
    private final UUID recordId = UUID.randomUUID();
    private final UUID triggerId = UUID.randomUUID();

    private MetacogTriggerDetailResponse mockResponse(TriggerStatus status, String insight) {
        MetacogTrigger entity = MetacogTrigger.builder()
                .triggerId(triggerId)
                .recordId(recordId)
                .domain(MetacogDomain.STUDY)
                .status(status)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .actualScore(status == TriggerStatus.COMPLETED ? 90.0 : null)
                .actualTimeMin(status == TriggerStatus.COMPLETED ? 75.0 : null)
                .actualSatisfaction(status == TriggerStatus.COMPLETED ? 60.0 : null)
                .maeScore(status == TriggerStatus.COMPLETED ? 10.0 : null)
                .maeTime(status == TriggerStatus.COMPLETED ? 15.0 : null)
                .maeSatisfaction(status == TriggerStatus.COMPLETED ? 10.0 : null)
                .build();
        return MetacogTriggerDetailResponse.of(entity, insight);
    }

    @Nested
    @DisplayName("POST /v1/metacog-triggers")
    class CreateMetacogTrigger {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 트리거를 반환한다")
        void success() throws Exception {
            given(metacogTriggerUseCase.createMetacogTrigger(any(), any()))
                    .willReturn(mockResponse(TriggerStatus.PREDICTED, null));

            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\","
                                    + "\"predicted_score\":80.0,\"predicted_time_min\":60.0,\"predicted_satisfaction\":70.0}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.trigger.trigger_id").value(triggerId.toString()))
                    .andExpect(jsonPath("$.trigger.status").value("PREDICTED"))
                    .andExpect(jsonPath("$.trigger.predicted_score").value(80.0));
        }

        @Test
        @DisplayName("필수 필드가 없으면 400을 반환한다")
        void invalidRequest_returns400() throws Exception {
            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"domain\":\"STUDY\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 404를 반환한다")
        void recordNotFound_returns404() throws Exception {
            given(metacogTriggerUseCase.createMetacogTrigger(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));

            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\","
                                    + "\"predicted_score\":80.0,\"predicted_time_min\":60.0,\"predicted_satisfaction\":70.0}"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("PATCH /v1/metacog-triggers/{triggerId}/result")
    class SubmitMetacogTriggerResult {

        @Test
        @DisplayName("정상 요청 시 200과 실제값/편차가 반영된 트리거를 반환한다")
        void success() throws Exception {
            given(metacogTriggerUseCase.submitMetacogTriggerResult(any(), any(), any()))
                    .willReturn(mockResponse(TriggerStatus.COMPLETED, "insight-text"));

            mockMvc.perform(patch("/v1/metacog-triggers/{triggerId}/result", triggerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"actual_score\":90.0,\"actual_time_min\":75.0,\"actual_satisfaction\":60.0}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trigger.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.trigger.mae_score").value(10.0))
                    .andExpect(jsonPath("$.insight").value("insight-text"));
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 404를 반환한다")
        void triggerNotFound_returns404() throws Exception {
            given(metacogTriggerUseCase.submitMetacogTriggerResult(any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

            mockMvc.perform(patch("/v1/metacog-triggers/{triggerId}/result", triggerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"actual_score\":90.0,\"actual_time_min\":75.0,\"actual_satisfaction\":60.0}"))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("다른 사용자의 트리거면 403을 반환한다")
        void forbidden_returns403() throws Exception {
            willThrow(new BusinessException(ErrorCode.FORBIDDEN))
                    .given(metacogTriggerUseCase).submitMetacogTriggerResult(any(), any(), any());

            mockMvc.perform(patch("/v1/metacog-triggers/{triggerId}/result", triggerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"actual_score\":90.0,\"actual_time_min\":75.0,\"actual_satisfaction\":60.0}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /v1/metacog-triggers/{triggerId}/report")
    class GetMetacogTriggerReport {

        @Test
        @DisplayName("정상 요청 시 200과 인사이트가 포함된 리포트를 반환한다")
        void success() throws Exception {
            given(metacogTriggerUseCase.getMetacogTriggerReport(any(), any()))
                    .willReturn(mockResponse(TriggerStatus.COMPLETED, "report-insight"));

            mockMvc.perform(get("/v1/metacog-triggers/{triggerId}/report", triggerId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trigger.trigger_id").value(triggerId.toString()))
                    .andExpect(jsonPath("$.insight").value("report-insight"));
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 404를 반환한다")
        void triggerNotFound_returns404() throws Exception {
            given(metacogTriggerUseCase.getMetacogTriggerReport(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

            mockMvc.perform(get("/v1/metacog-triggers/{triggerId}/report", triggerId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("다른 사용자의 트리거면 403을 반환한다")
        void forbidden_returns403() throws Exception {
            given(metacogTriggerUseCase.getMetacogTriggerReport(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(get("/v1/metacog-triggers/{triggerId}/report", triggerId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isForbidden());
        }
    }
}
