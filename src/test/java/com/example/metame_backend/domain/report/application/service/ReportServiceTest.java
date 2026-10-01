package com.example.metame_backend.domain.report.application.service;

import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.objective.application.service.ObjectiveCatalogPolicy;
import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportResponse;
import com.example.metame_backend.domain.report.support.FakeReportRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService 단위 테스트")
class ReportServiceTest {

    // 다른 도메인의 협력 서비스와 AI 호출은 진짜 외부 경계로 보고 mock — 저장소만 Fake 사용
    @Mock private ReportAIPort reportAIPort;
    @Mock private MetacognitionAnalysisService metacognitionAnalysisService;
    @Mock private ObjectiveCatalogPolicy objectiveCatalogPolicy;

    private FakeReportRepository reportRepository;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportRepository = new FakeReportRepository();
        reportService = new ReportService(
                reportRepository, reportAIPort, metacognitionAnalysisService, objectiveCatalogPolicy);
    }

    private Report savedReport(UUID userId, ReportType reportType, LocalDate periodStart, LocalDate periodEnd) {
        Report report = Report.builder()
                .userId(userId)
                .reportType(reportType)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .content(Map.of("summary", "existing"))
                .accuracy(0.0)
                .nicknameUnlocked(false)
                .dayZeroUnlocked(false)
                .createdAt(LocalDateTime.now())
                .build();
        return reportRepository.save(report);
    }

    @Nested
    @DisplayName("리포트 생성")
    class CreateReport {

        @Test
        @DisplayName("정상 요청이면 AI 콘텐츠를 담은 리포트를 생성하여 저장한다")
        void success() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));

            MetacognitionSummary summary = MetacognitionSummary.empty();
            given(metacognitionAnalysisService.getUserSummary(userId, request.periodStart(), request.periodEnd()))
                    .willReturn(summary);
            given(objectiveCatalogPolicy.recommendMonsters(summary)).willReturn(List.of());
            given(reportAIPort.generateReportContent(
                    eq(ReportType.WEEKLY), eq(request.periodStart()), eq(request.periodEnd()), any(), any()))
                    .willReturn(Map.of("insight", "great week"));

            ReportResponse response = reportService.createReport(userId, request);

            assertThat(response.report().userId()).isEqualTo(userId);
            assertThat(response.report().reportType()).isEqualTo(ReportType.WEEKLY);
            assertThat(response.report().content()).containsEntry("insight", "great week");
            assertThat(reportRepository.existsByUserIdAndReportTypeAndPeriodStartAndPeriodEnd(
                    userId, ReportType.WEEKLY, request.periodStart(), request.periodEnd())).isTrue();
        }

        @Test
        @DisplayName("periodEnd가 periodStart보다 이전이면 VALIDATION_FAILED 예외가 발생한다")
        void invalidPeriod_throwsException() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 7), LocalDate.of(2026, 8, 1));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("동일 기간의 리포트가 이미 존재하면 REPORT_ALREADY_EXISTS 예외가 발생한다")
        void alreadyExists_throwsException() {
            UUID userId = UUID.randomUUID();
            LocalDate periodStart = LocalDate.of(2026, 8, 1);
            LocalDate periodEnd = LocalDate.of(2026, 8, 7);
            savedReport(userId, ReportType.WEEKLY, periodStart, periodEnd);

            GenerateReportRequest request = new GenerateReportRequest(ReportType.WEEKLY, periodStart, periodEnd);

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.REPORT_ALREADY_EXISTS));
        }
    }

    @Nested
    @DisplayName("리포트 단건 조회")
    class GetReport {

        @Test
        @DisplayName("본인의 리포트를 정상 조회한다")
        void success() {
            UUID userId = UUID.randomUUID();
            Report report = savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

            ReportResponse response = reportService.getReport(userId, report.getReportId());

            assertThat(response.report().reportId()).isEqualTo(report.getReportId());
            assertThat(response.report().userId()).isEqualTo(userId);
        }

        @Test
        @DisplayName("존재하지 않는 리포트를 조회하면 REPORT_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            UUID userId = UUID.randomUUID();

            assertThatThrownBy(() -> reportService.getReport(userId, UUID.randomUUID()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.REPORT_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 리포트를 조회하면 FORBIDDEN 예외가 발생한다")
        void otherUsersReport_throwsForbidden() {
            UUID ownerId = UUID.randomUUID();
            UUID attackerId = UUID.randomUUID();
            Report report = savedReport(ownerId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));

            assertThatThrownBy(() -> reportService.getReport(attackerId, report.getReportId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("리포트 목록 조회")
    class ListReports {

        @Test
        void combinesTypeAndDateFiltersBeforePagination() {
            UUID userId = UUID.randomUUID();
            savedReport(userId, ReportType.WEEKLY, LocalDate.now(), LocalDate.now());
            savedReport(userId, ReportType.MONTHLY, LocalDate.now(), LocalDate.now());
            savedReport(UUID.randomUUID(), ReportType.WEEKLY, LocalDate.now(), LocalDate.now());

            ReportListResponse response = reportService.listReports(
                    userId, ReportType.WEEKLY, 1, 1, LocalDate.now(), LocalDate.now());

            assertThat(response.reports()).hasSize(1);
            assertThat(response.reports().get(0).reportType()).isEqualTo(ReportType.WEEKLY);
            assertThat(response.pageInfo().totalElements()).isEqualTo(1);
        }

        @Test
        void rejectsReversedDateRange() {
            assertThatThrownBy(() -> reportService.listReports(UUID.randomUUID(), null, 1, 20,
                    LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 1)))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("reportType 필터를 지정하면 해당 타입의 리포트만 반환한다")
        void filterByReportType() {
            UUID userId = UUID.randomUUID();
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

            ReportListResponse response = reportService.listReports(userId, ReportType.WEEKLY, 1, 20, null, null);

            assertThat(response.reports()).hasSize(1);
            assertThat(response.reports().get(0).reportType()).isEqualTo(ReportType.WEEKLY);
        }

        @Test
        @DisplayName("필터가 없으면 본인의 모든 리포트를 최신순으로 반환한다")
        void noFilter_returnsAllOwnReports() {
            UUID userId = UUID.randomUUID();
            UUID otherUserId = UUID.randomUUID();
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));
            savedReport(otherUserId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));

            ReportListResponse response = reportService.listReports(userId, null, 1, 20, null, null);

            assertThat(response.reports()).hasSize(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(2);
        }
    }
}
