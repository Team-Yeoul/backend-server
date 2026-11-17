package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogDeviationDto;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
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

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean MetacogTriggerUseCase metacogTriggerUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();
    private final UUID recordId = UUID.randomUUID();
    private final UUID triggerId = UUID.randomUUID();

    private MetacogTriggerDto triggerDto(TriggerStatus status) {
        boolean completed = status == TriggerStatus.COMPLETED;
        MetacogTrigger entity = MetacogTrigger.builder()
                .triggerId(triggerId)
                .recordId(recordId)
                .domain(MetacogDomain.STUDY)
                .status(status)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .actualScore(completed ? 90.0 : null)
                .actualTimeMin(completed ? 75.0 : null)
                .actualSatisfaction(completed ? 60.0 : null)
                .maeScore(completed ? 10.0 : null)
                .maeTime(completed ? 15.0 : null)
                .maeSatisfaction(completed ? 10.0 : null)
                .build();
        return MetacogTriggerDto.from(entity);
    }

    @Nested
    @DisplayName("POST /v1/metacog-triggers")
    class CreateMetacogTrigger {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 트리거를 반환한다")
        void success() throws Exception {
            given(metacogTriggerUseCase.createMetacogTrigger(any(), any()))
                    .willReturn(new MetacogTriggerResponse(triggerDto(TriggerStatus.PREDICTED)));

            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\","
                                    + "\"predicted_score\":80.0,\"predicted_time_min\":60.0,\"predicted_satisfaction\":70.0}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.trigger.trigger_id").value(triggerId.toString()))
                    .andExpect(jsonPath("$.trigger.status").value("PREDICTED"))
                    .andExpect(jsonPath("$.trigger.predicted_score").value(80.0))
                    .andExpect(jsonPath("$.insight").doesNotExist());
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
        @DisplayName("정상 요청 시 200과 COMPLETED 트리거를 반환하며 인사이트는 포함하지 않는다")
        void success() throws Exception {
            given(metacogTriggerUseCase.submitMetacogTriggerResult(any(), any(), any()))
                    .willReturn(new MetacogTriggerResponse(triggerDto(TriggerStatus.COMPLETED)));

            mockMvc.perform(patch("/v1/metacog-triggers/{triggerId}/result", triggerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"actual_score\":90.0,\"actual_time_min\":75.0,\"actual_satisfaction\":60.0}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trigger.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.trigger.mae_score").value(10.0))
                    .andExpect(jsonPath("$.insight").doesNotExist());
        }

        @Test
        @DisplayName("이미 결과가 입력된 트리거면 409를 반환한다")
        void invalidStatus_returns409() throws Exception {
            willThrow(new BusinessException(ErrorCode.METACOG_TRIGGER_INVALID_STATUS))
                    .given(metacogTriggerUseCase).submitMetacogTriggerResult(any(), any(), any());

            mockMvc.perform(patch("/v1/metacog-triggers/{triggerId}/result", triggerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .content("{\"actual_score\":90.0,\"actual_time_min\":75.0,\"actual_satisfaction\":60.0}"))
                    .andExpect(status().isConflict());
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
    }

    @Nested
    @DisplayName("GET /v1/metacog-triggers/{triggerId}/report")
    class GetMetacogTriggerReport {

        @Test
        @DisplayName("정상 요청 시 200과 편차, 인사이트가 포함된 리포트를 반환한다")
        void success() throws Exception {
            given(metacogTriggerUseCase.getMetacogTriggerReport(any(), any()))
                    .willReturn(new MetacogTriggerReportResponse(
                            triggerDto(TriggerStatus.COMPLETED),
                            new MetacogDeviationDto(10.0, 25.0, -10.0),
                            "report-insight", MetacogTriggerReportResponse.InsightSource.AI));

            mockMvc.perform(get("/v1/metacog-triggers/{triggerId}/report", triggerId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trigger.trigger_id").value(triggerId.toString()))
                    .andExpect(jsonPath("$.deviation.score_pts").value(10.0))
                    .andExpect(jsonPath("$.deviation.time_pct").value(25.0))
                    .andExpect(jsonPath("$.deviation.satisfaction_pts").value(-10.0))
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
    }

    @Nested
    @DisplayName("GET /v1/metacog-triggers/deviations")
    class GetMetacogDeviations {

        @Test
        @DisplayName("domain 쿼리를 전달하면 해당 영역으로 조회한다")
        void withDomain() throws Exception {
            MetacogDeviationsResponse response = new MetacogDeviationsResponse(null, null, List.of(
                    new MetacogDeviationsResponse.DomainSeries(MetacogDomain.STUDY, 0, List.of(), List.of(),
                            new MetacogDeviationsResponse.PageInfo(0, 50, 0, 0))));
            given(metacogTriggerUseCase.getMetacogDeviations(any(), eq(MetacogDomain.STUDY), any(), any(), any(), any())).willReturn(response);

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .param("domain", "STUDY")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.domains[0].domain").value("STUDY"))
                    .andExpect(jsonPath("$.domains[0].completed_count").value(0));
        }

        @Test
        @DisplayName("domain을 생략하면 null로 전체 영역을 조회한다")
        void withoutDomain() throws Exception {
            given(metacogTriggerUseCase.getMetacogDeviations(any(), eq(null), any(), any(), any(), any()))
                    .willReturn(new MetacogDeviationsResponse(null, null, List.of()));

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.domains").isArray());
        }

        @Test
        @DisplayName("잘못된 domain 값이면 400을 반환한다")
        void invalidDomain_returns400() throws Exception {
            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .param("domain", "UNKNOWN")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isBadRequest());
        }
    }
}
