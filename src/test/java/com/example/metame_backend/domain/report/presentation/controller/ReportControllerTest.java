package com.example.metame_backend.domain.report.presentation.controller;

import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportResponse;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = ReportController.class)
@DisplayName("ReportController 단위 테스트")
class ReportControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean ReportUseCase reportUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private Report sampleReport(UUID userId, UUID reportId) {
        return Report.builder()
                .reportId(reportId)
                .userId(userId)
                .reportType(ReportType.WEEKLY)
                .content(Map.of("insight", "great week"))
                .periodStart(LocalDate.of(2026, 8, 1))
                .periodEnd(LocalDate.of(2026, 8, 7))
                .accuracy(0.0)
                .nicknameUnlocked(false)
                .dayZeroUnlocked(false)
                .createdAt(LocalDateTime.of(2026, 8, 8, 0, 0))
                .build();
    }

    @Nested
    @DisplayName("POST /v1/reports")
    class GenerateReport {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 리포트를 반환한다")
        void success() throws Exception {
            UUID reportId = UUID.randomUUID();
            given(reportUseCase.createReport(any(), any()))
                    .willReturn(ReportResponse.of(sampleReport(testUserId, reportId)));

            mockMvc.perform(post("/v1/reports")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"report_type\":\"WEEKLY\",\"period_start\":\"2026-08-01\",\"period_end\":\"2026-08-07\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.report.report_id").value(reportId.toString()))
                    .andExpect(jsonPath("$.report.report_type").value("WEEKLY"));
        }

        @Test
        @DisplayName("동일 기간의 리포트가 이미 존재하면 409를 반환한다")
        void alreadyExists_returns409() throws Exception {
            given(reportUseCase.createReport(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS));

            mockMvc.perform(post("/v1/reports")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"report_type\":\"WEEKLY\",\"period_start\":\"2026-08-01\",\"period_end\":\"2026-08-07\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("필수 값이 없으면 400을 반환한다")
        void missingField_returns400() throws Exception {
            mockMvc.perform(post("/v1/reports")
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"period_start\":\"2026-08-01\",\"period_end\":\"2026-08-07\"}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /v1/reports")
    class ListReports {

        @ParameterizedTest
        @EnumSource(ReportType.class)
        void canonicalTypeFiltersAreAccepted(ReportType type) throws Exception {
            given(reportUseCase.listReports(testUserId, type, 1, 1, null, null))
                    .willReturn(ReportListResponse.of(org.springframework.data.domain.Page.empty()));
            mockMvc.perform(get("/v1/reports").param("report_type", type.name()).param("size", "1")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk());
            verify(reportUseCase).listReports(testUserId, type, 1, 1, null, null);
        }

        @ParameterizedTest
        @ValueSource(strings = {"WEEK", "MONTH", "MY_REPORT", "OBJECTIVE_FEEDBACK"})
        void unsupportedTypesReturn400(String type) throws Exception {
            mockMvc.perform(get("/v1/reports").param("report_type", type)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(reportUseCase);
        }

        @Test
        @DisplayName("정상 요청 시 200과 리포트 목록을 반환한다")
        void success() throws Exception {
            Report report = sampleReport(testUserId, UUID.randomUUID());
            org.springframework.data.domain.Page<Report> page =
                    new org.springframework.data.domain.PageImpl<>(List.of(report));
            given(reportUseCase.listReports(any(), any(), anyInt(), anyInt(), any(), any()))
                    .willReturn(ReportListResponse.of(page));

            mockMvc.perform(get("/v1/reports")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.reports[0].report_type").value("WEEKLY"))
                    .andExpect(jsonPath("$.page_info.total_elements").value(1));
        }
    }

    @Nested
    @DisplayName("GET /v1/reports/{reportId}")
    class GetReport {

        @Test
        @DisplayName("본인의 리포트를 조회하면 200을 반환한다")
        void success() throws Exception {
            UUID reportId = UUID.randomUUID();
            given(reportUseCase.getReport(testUserId, reportId))
                    .willReturn(ReportResponse.of(sampleReport(testUserId, reportId)));

            mockMvc.perform(get("/v1/reports/{reportId}", reportId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.report.report_id").value(reportId.toString()));
        }

        @Test
        @DisplayName("존재하지 않는 리포트를 조회하면 404를 반환한다")
        void notFound_returns404() throws Exception {
            UUID reportId = UUID.randomUUID();
            given(reportUseCase.getReport(testUserId, reportId))
                    .willThrow(new BusinessException(ErrorCode.REPORT_NOT_FOUND));

            mockMvc.perform(get("/v1/reports/{reportId}", reportId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("다른 사용자의 리포트를 조회하면 403을 반환한다 (IDOR 방지 회귀 테스트)")
        void otherUsersReport_returns403() throws Exception {
            UUID reportId = UUID.randomUUID();
            given(reportUseCase.getReport(testUserId, reportId))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(get("/v1/reports/{reportId}", reportId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isForbidden());
        }
    }
}
