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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService 단위 테스트")
class ReportServiceTest {

    // 2026-11-19 16:00 UTC = 2026-11-20 01:00 KST. UTC 날짜와 KST 날짜가 다른 순간이다.
    private static final Instant NOW = Instant.parse("2026-11-19T16:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    // 다른 도메인의 협력 서비스와 AI 호출은 진짜 외부 경계로 보고 mock
    @Mock private ReportAIPort reportAIPort;
    @Mock private MetacognitionAnalysisService metacognitionAnalysisService;
    @Mock private ObjectiveCatalogPolicy objectiveCatalogPolicy;

    private RecordingReportRepository reportRepository;
    private ReportService reportService;

    /** 잠금 호출을 기록하고, 저장 시 DB 유니크 위반을 흉내 낼 수 있는 저장소. */
    static class RecordingReportRepository extends FakeReportRepository {
        final List<UUID> lockedUsers = new ArrayList<>();
        RuntimeException saveFailure;

        @Override
        public void lockUserForReportGeneration(UUID userId) {
            lockedUsers.add(userId);
        }

        @Override
        public Report save(Report report) {
            if (saveFailure != null) {
                throw saveFailure;
            }
            return super.save(report);
        }
    }

    @BeforeEach
    void setUp() {
        reportRepository = new RecordingReportRepository();
        reportService = new ReportService(
                reportRepository, reportAIPort, metacognitionAnalysisService, objectiveCatalogPolicy,
                CLOCK, new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class)),
                new com.example.metame_backend.domain.notification.support.FakeNotificationUseCase());
    }

    private Report savedReport(UUID userId, ReportType reportType, LocalDate periodStart, LocalDate periodEnd,
                               LocalDateTime createdAt) {
        Report report = Report.builder()
                .userId(userId)
                .reportType(reportType)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .content(Map.of("summary", "existing"))
                .accuracy(0.0)
                .nicknameUnlocked(false)
                .dayZeroUnlocked(false)
                .createdAt(createdAt)
                .build();
        return reportRepository.save(report);
    }

    private void stubAnalysisInputs(UUID userId, GenerateReportRequest request) {
        MetacognitionSummary summary = MetacognitionSummary.empty();
        given(metacognitionAnalysisService.getUserSummary(userId, request.periodStart(), request.periodEnd()))
                .willReturn(summary);
        given(objectiveCatalogPolicy.recommendMonsters(summary)).willReturn(List.of());
    }

    @Nested
    @DisplayName("리포트 생성")
    class CreateReport {

        @Test
        @DisplayName("정상 요청이면 AI 콘텐츠를 담은 리포트를 생성하여 저장하고, 저장 시각은 UTC로 기록한다")
        void success() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            stubAnalysisInputs(userId, request);
            given(reportAIPort.generateReportContent(
                    eq(ReportType.WEEKLY), eq(request.periodStart()), eq(request.periodEnd()), any(), any()))
                    .willReturn(Map.of("insight", "great week"));

            ReportResponse response = reportService.createReport(userId, request);

            assertThat(response.report().userId()).isEqualTo(userId);
            assertThat(response.report().reportType()).isEqualTo(ReportType.WEEKLY);
            assertThat(response.report().content()).containsEntry("insight", "great week");
            assertThat(reportRepository.existsByUserIdAndReportTypeAndPeriodStart(
                    userId, ReportType.WEEKLY, request.periodStart())).isTrue();
            assertThat(reportRepository.lockedUsers).containsExactly(userId);
            assertThat(reportRepository.existsByUserIdAndCreatedAtBetween(
                    userId, LocalDateTime.of(2026, 11, 19, 16, 0), LocalDateTime.of(2026, 11, 19, 16, 1))).isTrue();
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
        @DisplayName("같은 유형과 시작일의 리포트가 있으면 종료일이 달라도 REPORT_ALREADY_EXISTS이고 AI를 호출하지 않는다")
        void sameTypeAndStart_butDifferentEnd_isRejectedBeforeAi() {
            UUID userId = UUID.randomUUID();
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 8, 8, 9, 0));

            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 14));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.REPORT_ALREADY_EXISTS));
            verifyNoInteractions(reportAIPort);
        }

        @Test
        @DisplayName("저장 단계에서 리포트 시작일 유니크 인덱스 위반이 나면 REPORT_ALREADY_EXISTS로 번역한다")
        void uniqueIndexViolationOnSave_isMappedToAlreadyExists() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            stubAnalysisInputs(userId, request);
            given(reportAIPort.generateReportContent(any(), any(), any(), any(), any()))
                    .willReturn(Map.of("insight", "race"));
            reportRepository.saveFailure = new DataIntegrityViolationException("could not execute statement",
                    new RuntimeException("duplicate key value violates unique constraint \"uk_reports_user_type_period_start\""));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.REPORT_ALREADY_EXISTS));
        }

        @Test
        @DisplayName("다른 제약 조건의 무결성 위반은 번역하지 않고 그대로 전파한다")
        void otherConstraintViolation_isNotTranslated() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            stubAnalysisInputs(userId, request);
            given(reportAIPort.generateReportContent(any(), any(), any(), any(), any()))
                    .willReturn(Map.of("insight", "x"));
            reportRepository.saveFailure = new DataIntegrityViolationException("fk violation",
                    new RuntimeException("insert violates foreign key constraint \"reports_user_id_fkey\""));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @DisplayName("AI 호출이 실패하면 예외를 그대로 전파하고 리포트를 저장하지 않는다 (재생성이 막히지 않음)")
        void aiFailure_propagatesAndSavesNothing() {
            UUID userId = UUID.randomUUID();
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            stubAnalysisInputs(userId, request);
            given(reportAIPort.generateReportContent(any(), any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
            assertThat(reportRepository.existsByUserIdAndReportTypeAndPeriodStart(
                    userId, ReportType.WEEKLY, request.periodStart())).isFalse();
            assertThat(reportRepository.lockedUsers).isEmpty();
        }

        @Test
        @DisplayName("KST 오늘 이미 리포트가 있으면 REPORT_DAILY_LIMIT_EXCEEDED이고 AI를 호출하지 않는다")
        void dailyLimit_sameKstDay_isRejectedBeforeAi() {
            UUID userId = UUID.randomUUID();
            // KST 2026-11-20 02:00 = UTC 2026-11-19 17:00 (오늘 KST 안에 있음)
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 11, 19, 17, 0));

            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.REPORT_DAILY_LIMIT_EXCEEDED));
            verifyNoInteractions(reportAIPort);
        }

        @Test
        @DisplayName("UTC 날짜는 같아도 KST 날짜가 다른 리포트는 오늘 한도를 막지 않는다")
        void dailyLimit_sameUtcDayButPreviousKstDay_isAllowed() {
            UUID userId = UUID.randomUUID();
            // KST 2026-11-19 19:00 = UTC 2026-11-19 10:00. UTC 날짜로 보면 오늘이지만 KST로는 어제다.
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 11, 19, 10, 0));

            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));
            stubAnalysisInputs(userId, request);
            given(reportAIPort.generateReportContent(any(), any(), any(), any(), any()))
                    .willReturn(Map.of("insight", "ok"));

            ReportResponse response = reportService.createReport(userId, request);

            assertThat(response.report().reportType()).isEqualTo(ReportType.WEEKLY);
            verify(reportAIPort).generateReportContent(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("한도 확인은 AI 호출 전에 이루어진다")
        void dailyLimitCheck_happensBeforeAiCall() {
            UUID userId = UUID.randomUUID();
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 11, 19, 17, 30));
            GenerateReportRequest request = new GenerateReportRequest(
                    ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7));

            assertThatThrownBy(() -> reportService.createReport(userId, request))
                    .isInstanceOf(BusinessException.class);
            verify(reportAIPort, never()).generateReportContent(any(), any(), any(), any(), any());
        }
    }

    @Nested
    @DisplayName("리포트 단건 조회")
    class GetReport {

        @Test
        @DisplayName("본인의 리포트를 정상 조회한다")
        void success() {
            UUID userId = UUID.randomUUID();
            Report report = savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 8, 1, 9, 0));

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
            Report report = savedReport(ownerId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 8, 8, 9, 0));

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
        @DisplayName("날짜 필터는 KST 달력일 기준이며 타입 필터와 함께 페이지 전에 적용된다")
        void combinesTypeAndKstDateFiltersBeforePagination() {
            UUID userId = UUID.randomUUID();
            // KST 2026-11-20 02:00 = UTC 2026-11-19 17:00 -> KST 11-20 에 속함
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 11, 19, 17, 0));
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 11, 19, 17, 0));
            savedReport(UUID.randomUUID(), ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 11, 19, 17, 0));

            LocalDate kstToday = LocalDate.of(2026, 11, 20);
            ReportListResponse response = reportService.listReports(userId, ReportType.WEEKLY, 1, 1, kstToday, kstToday);

            assertThat(response.reports()).hasSize(1);
            assertThat(response.reports().get(0).reportType()).isEqualTo(ReportType.WEEKLY);
            assertThat(response.pageInfo().totalElements()).isEqualTo(1);
        }

        @Test
        @DisplayName("KST 종료일 경계: 다음날 KST 00:00에 생성된 리포트는 종료일 필터에 포함되지 않는다")
        void endDateBoundaryIsKstMidnight() {
            UUID userId = UUID.randomUUID();
            // KST 2026-11-21 00:00 = UTC 2026-11-20 15:00
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 11, 20, 15, 0));

            ReportListResponse response = reportService.listReports(userId, null, 1, 20,
                    LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20));

            assertThat(response.reports()).isEmpty();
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
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 8, 8, 9, 0));
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 8, 1, 9, 0));

            ReportListResponse response = reportService.listReports(userId, ReportType.WEEKLY, 1, 20, null, null);

            assertThat(response.reports()).hasSize(1);
            assertThat(response.reports().get(0).reportType()).isEqualTo(ReportType.WEEKLY);
        }

        @Test
        @DisplayName("필터가 없으면 본인의 모든 리포트를 최신순으로 반환한다")
        void noFilter_returnsAllOwnReports() {
            UUID userId = UUID.randomUUID();
            UUID otherUserId = UUID.randomUUID();
            savedReport(userId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 8, 8, 9, 0));
            savedReport(userId, ReportType.MONTHLY, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
                    LocalDateTime.of(2026, 8, 1, 9, 0));
            savedReport(otherUserId, ReportType.WEEKLY, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 7),
                    LocalDateTime.of(2026, 8, 8, 9, 0));

            ReportListResponse response = reportService.listReports(userId, null, 1, 20, null, null);

            assertThat(response.reports()).hasSize(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(2);
        }
    }
}
