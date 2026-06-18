package com.example.metame_backend.domain.report.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.AnswerType;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import com.example.metame_backend.domain.report.presentation.dto.request.CreateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportDetailResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService 단위 테스트")
class ReportServiceTest {

    @InjectMocks
    private ReportService reportService;

    @Mock
    private ReportRepositoryPort reportRepository;

    @Mock
    private DailyRecordRepositoryPort dailyRecordRepository;

    @Mock
    private DailyQuestionRepositoryPort dailyQuestionRepository;

    @Mock
    private MetacogTriggerRepositoryPort metacogTriggerRepository;

    @Mock
    private UserProfileRepositoryPort userProfileRepository;

    @Mock
    private AccuracyLogRepositoryPort accuracyLogRepository;

    @Mock
    private NicknameRepositoryPort nicknameRepository;

    @Test
    @DisplayName("격주 기록 기반 REPORT_ME를 생성하고 정확도 80% 이상이면 AI 별명을 생성한다")
    void generateReport_Success() {
        UUID userId = UUID.randomUUID();
        UUID firstRecordId = UUID.randomUUID();
        UUID secondRecordId = UUID.randomUUID();
        LocalDate startDate = LocalDate.of(2026, 5, 1);
        LocalDate endDate = LocalDate.of(2026, 5, 14);

        List<DailyRecordEntity> records = List.of(
                DailyRecordEntity.builder()
                        .recordId(firstRecordId)
                        .userId(userId)
                        .createdAt(startDate.atTime(9, 0))
                        .build(),
                DailyRecordEntity.builder()
                        .recordId(secondRecordId)
                        .userId(userId)
                        .createdAt(endDate.atTime(9, 0))
                        .build()
        );
        List<DailyQuestionEntity> questions = List.of(
                DailyQuestionEntity.builder()
                        .questionId(UUID.randomUUID())
                        .recordId(firstRecordId)
                        .questionType(QuestionType.DISCOVERY_CONTEXT)
                        .questionText("오늘 발견한 나다움은 무엇인가요?")
                        .answerType(AnswerType.TEXT)
                        .userAnswer("문제를 차분히 쪼개고 음악 작업처럼 구조화했다.")
                        .userAnswerTags(List.of("문제해결", "음악", "구조화"))
                        .emotionTag("차분함")
                        .sceneDescription("복잡한 일을 작은 단계로 나누었다.")
                        .isMyselfMoment(true)
                        .myselfMomentDesc("문제를 해결할 때 침착하게 구조를 먼저 본다.")
                        .depthScore(4)
                        .build(),
                DailyQuestionEntity.builder()
                        .questionId(UUID.randomUUID())
                        .recordId(secondRecordId)
                        .questionType(QuestionType.GROWTH_CONTEXT)
                        .questionText("최근 성장한 점은 무엇인가요?")
                        .answerType(AnswerType.TEXT)
                        .userAnswer("사람들과 협업하면서 선택 기준을 더 분명히 설명했다.")
                        .userAnswerTags(List.of("협업", "설명", "선택"))
                        .emotionTag("긴장")
                        .sceneDescription("회의에서 기준을 말로 정리했다.")
                        .isMyselfMoment(true)
                        .myselfMomentDesc("관계 안에서도 분석적으로 판단했다.")
                        .depthScore(4)
                        .build()
        );
        List<MetacogTriggerEntity> triggers = List.of(
                MetacogTriggerEntity.builder()
                        .triggerId(UUID.randomUUID())
                        .recordId(firstRecordId)
                        .userId(userId)
                        .domain(MetacogDomain.WORK)
                        .predictedScore(80)
                        .predictedTimeMin(60)
                        .predictedSatisfaction(70)
                        .actualScore(85.0)
                        .actualTimeMin(70.0)
                        .actualSatisfaction(75.0)
                        .maeScore(5.0)
                        .maeTime(10.0)
                        .maeSatisfaction(5.0)
                        .createdAt(startDate.atTime(10, 0))
                        .build()
        );
        List<AccuracyLogEntity> accuracyLogs = List.of(
                AccuracyLogEntity.builder()
                        .logId(UUID.randomUUID())
                        .userId(userId)
                        .accuracyPercent(75)
                        .xpDelta(4.0)
                        .maeDelta(1.0)
                        .scoreBasis(ScoreBasis.BOTH)
                        .createdAt(startDate.atTime(12, 0))
                        .build(),
                AccuracyLogEntity.builder()
                        .logId(UUID.randomUUID())
                        .userId(userId)
                        .accuracyPercent(82)
                        .xpDelta(5.0)
                        .maeDelta(2.0)
                        .scoreBasis(ScoreBasis.BOTH)
                        .createdAt(endDate.atTime(12, 0))
                        .build()
        );
        UserProfileEntity profile = UserProfileEntity.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .userFirstSentence("나는 문제를 차분히 해결하는 사람이다.")
                .selfStrength("문제 해결 능력")
                .othersFeedback("침착하다")
                .favoriteThing("음악")
                .aiFirstSentence("나는 음악처럼 문제를 구조화하는 사람이다.")
                .build();

        given(dailyRecordRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                any(UUID.class), any(LocalDateTime.class), any(LocalDateTime.class))).willReturn(records);
        given(dailyQuestionRepository.findByRecordIdIn(List.of(firstRecordId, secondRecordId))).willReturn(questions);
        given(metacogTriggerRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                any(UUID.class), any(LocalDateTime.class), any(LocalDateTime.class))).willReturn(triggers);
        given(accuracyLogRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                any(UUID.class), any(LocalDateTime.class), any(LocalDateTime.class))).willReturn(accuracyLogs);
        given(userProfileRepository.findByUserId(userId)).willReturn(Optional.of(profile));
        given(reportRepository.existsByUserIdAndReportTypeAndPeriod(userId, ReportType.REPORT_ME, startDate, endDate))
                .willReturn(false);
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.SELF))
                .willReturn(Optional.empty());
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.OTHERS))
                .willReturn(Optional.empty());
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.AI))
                .willReturn(Optional.empty());
        given(nicknameRepository.save(any(NicknameEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(reportRepository.save(any(ReportEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ReportDetailResponse response = reportService.generateReport(
                userId,
                new GenerateReportRequest(ReportType.REPORT_ME, startDate, endDate)
        );

        assertThat(response.reportType()).isEqualTo(ReportType.REPORT_ME);
        assertThat(response.content()).containsKeys(
                "report_me",
                "period",
                "accuracy_gauge",
                "profile_axes",
                "strengths_and_weaknesses",
                "interest_keyword_clusters",
                "energy_patterns",
                "growth_indicator",
                "day_zero_comparison",
                "nickname_mirrors"
        );

        Map<String, Object> period = section(response.content(), "period");
        assertThat(period.get("eligible_for_report")).isEqualTo(true);
        assertThat(period.get("span_days")).isEqualTo(14L);

        Map<String, Object> accuracyGauge = section(response.content(), "accuracy_gauge");
        assertThat(accuracyGauge.get("current_accuracy")).isEqualTo(82);
        assertThat(accuracyGauge.get("nickname_unlocked")).isEqualTo(true);

        Map<String, Object> reportMe = section(response.content(), "report_me");
        assertThat(reportMe.get("title")).isEqualTo("격주 리포트미");
        assertThat(reportMe.get("llm_status")).isEqualTo("DISABLED_STUB");
        assertThat(reportMe).containsKeys("identity_summary", "observed_traits", "recommendations", "evidence_summary");

        ArgumentCaptor<NicknameEntity> nicknameCaptor = ArgumentCaptor.forClass(NicknameEntity.class);
        verify(nicknameRepository).save(nicknameCaptor.capture());
        assertThat(nicknameCaptor.getValue().getNicknameType()).isEqualTo(NicknameType.AI);

        ArgumentCaptor<ReportEntity> reportCaptor = ArgumentCaptor.forClass(ReportEntity.class);
        verify(reportRepository).save(reportCaptor.capture());
        assertThat(reportCaptor.getValue().getContent()).isEqualTo(response.content());
    }

    @Test
    @DisplayName("리포트 생성 요청이 null이면 최근 14일 REPORT_ME로 생성한다")
    void generateReport_NullRequest_UsesReportMeDefaultPeriod() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        LocalDate defaultStartDate = today.minusDays(13);

        given(reportRepository.existsByUserIdAndReportTypeAndPeriod(userId, ReportType.REPORT_ME, defaultStartDate, today))
                .willReturn(false);
        given(dailyRecordRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                eq(userId), eq(defaultStartDate.atStartOfDay()), eq(today.atTime(23, 59, 59, 999999999))))
                .willReturn(List.of());
        given(metacogTriggerRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                eq(userId), eq(defaultStartDate.atStartOfDay()), eq(today.atTime(23, 59, 59, 999999999))))
                .willReturn(List.of());
        given(accuracyLogRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
                eq(userId), eq(defaultStartDate.atStartOfDay()), eq(today.atTime(23, 59, 59, 999999999))))
                .willReturn(List.of());
        given(userProfileRepository.findByUserId(userId)).willReturn(Optional.empty());
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.SELF))
                .willReturn(Optional.empty());
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.OTHERS))
                .willReturn(Optional.empty());
        given(nicknameRepository.findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.AI))
                .willReturn(Optional.empty());
        given(reportRepository.save(any(ReportEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ReportDetailResponse response = reportService.generateReport(userId, null);

        assertThat(response.reportType()).isEqualTo(ReportType.REPORT_ME);
        Map<String, Object> period = section(response.content(), "period");
        assertThat(period.get("start_date")).isEqualTo(defaultStartDate.toString());
        assertThat(period.get("end_date")).isEqualTo(today.toString());
        assertThat(period.get("eligible_for_report")).isEqualTo(false);
    }

    @Test
    @DisplayName("같은 사용자, 타입, 기간 리포트가 이미 있으면 생성하지 않는다")
    void generateReport_DuplicatePeriod_ThrowsException() {
        UUID userId = UUID.randomUUID();
        LocalDate startDate = LocalDate.of(2026, 6, 1);
        LocalDate endDate = LocalDate.of(2026, 6, 14);

        given(reportRepository.existsByUserIdAndReportTypeAndPeriod(userId, ReportType.REPORT_ME, startDate, endDate))
                .willReturn(true);

        assertThatThrownBy(() -> reportService.generateReport(
                userId,
                new GenerateReportRequest(ReportType.REPORT_ME, startDate, endDate)
        )).isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_ALREADY_EXISTS);

        verify(reportRepository, never()).save(any(ReportEntity.class));
    }

    @Test
    @DisplayName("수동 리포트를 저장한다")
    void createReport_Success() {
        UUID userId = UUID.randomUUID();
        Map<String, Object> content = Map.of(
                "summary", "이번 주 기록 요약",
                "questions", List.of("반복된 감정은 무엇인가요?", "선택 기준은 무엇이었나요?")
        );

        given(reportRepository.save(any(ReportEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ReportDetailResponse response = reportService.createReport(
                userId,
                new CreateReportRequest(ReportType.WEEK, content)
        );

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.reportType()).isEqualTo(ReportType.WEEK);
        assertThat(response.content()).isEqualTo(content);

        ArgumentCaptor<ReportEntity> reportCaptor = ArgumentCaptor.forClass(ReportEntity.class);
        verify(reportRepository).save(reportCaptor.capture());
        assertThat(reportCaptor.getValue().getUserId()).isEqualTo(userId);
        assertThat(reportCaptor.getValue().getReportType()).isEqualTo(ReportType.WEEK);
    }

    @Test
    @DisplayName("수동 리포트 period 날짜가 잘못되면 저장하지 않는다")
    void createReport_InvalidPeriod_ThrowsException() {
        UUID userId = UUID.randomUUID();
        Map<String, Object> content = Map.of(
                "period", Map.of(
                        "start_date", "2026-06-14",
                        "end_date", "2026-06-01"
                )
        );

        assertThatThrownBy(() -> reportService.createReport(
                userId,
                new CreateReportRequest(ReportType.REPORT_ME, content)
        )).isInstanceOf(BusinessException.class)
                .hasMessage("startDate는 endDate보다 늦을 수 없습니다.");

        verify(reportRepository, never()).save(any(ReportEntity.class));
    }

    @Test
    @DisplayName("저장 중 유니크 충돌이 발생하면 중복 리포트 예외로 변환한다")
    void createReport_DuplicateIndexViolation_ThrowsReportAlreadyExists() {
        UUID userId = UUID.randomUUID();
        Map<String, Object> content = Map.of(
                "period", Map.of(
                        "start_date", "2026-06-01",
                        "end_date", "2026-06-14"
                ),
                "summary", "중복 리포트"
        );

        given(reportRepository.save(any(ReportEntity.class)))
                .willThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> reportService.createReport(
                userId,
                new CreateReportRequest(ReportType.REPORT_ME, content)
        )).isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("시작일이 종료일보다 늦으면 리포트 생성에 실패한다")
    void generateReport_StartDateAfterEndDate_ThrowsException() {
        UUID userId = UUID.randomUUID();

        assertThatThrownBy(() -> reportService.generateReport(
                userId,
                new GenerateReportRequest(ReportType.MONTH, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 1))
        )).isInstanceOf(BusinessException.class)
                .hasMessage("startDate는 endDate보다 늦을 수 없습니다.");

        verify(reportRepository, never()).save(any(ReportEntity.class));
    }

    @Test
    @DisplayName("리포트 상세 조회 시 소유자가 다르면 실패한다")
    void getReport_DifferentOwner_ThrowsException() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        ReportEntity report = ReportEntity.builder()
                .reportId(reportId)
                .userId(otherUserId)
                .reportType(ReportType.REPORT_ME)
                .content(Map.of("summary", "다른 사용자 리포트"))
                .build();

        given(reportRepository.findById(reportId)).willReturn(Optional.of(report));

        assertThatThrownBy(() -> reportService.getReport(userId, reportId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("리포트 목록을 타입과 기간으로 조회한다")
    void listReports_Success() {
        UUID userId = UUID.randomUUID();
        LocalDate startDate = LocalDate.of(2026, 6, 1);
        LocalDate endDate = LocalDate.of(2026, 6, 30);
        ReportEntity report = ReportEntity.builder()
                .reportId(UUID.randomUUID())
                .userId(userId)
                .reportType(ReportType.MONTH)
                .content(Map.of("summary", "월간 리포트"))
                .createdAt(LocalDateTime.of(2026, 6, 30, 9, 0))
                .build();

        given(reportRepository.search(
                eq(userId),
                eq(ReportType.MONTH),
                eq(startDate.atStartOfDay()),
                eq(endDate.atTime(23, 59, 59, 999999999)),
                any(Pageable.class)
        )).willReturn(new PageImpl<>(List.of(report)));

        ReportListResponse response = reportService.listReports(
                userId,
                ReportType.MONTH,
                1,
                20,
                startDate,
                endDate
        );

        assertThat(response.reports()).hasSize(1);
        assertThat(response.reports().get(0).reportType()).isEqualTo(ReportType.MONTH);
        assertThat(response.pageInfo().totalElements()).isEqualTo(1);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> section(Map<String, Object> content, String key) {
        return (Map<String, Object>) content.get(key);
    }
}
