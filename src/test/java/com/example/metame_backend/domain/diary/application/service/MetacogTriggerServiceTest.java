package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.DeviationDirection;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogMetric;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
import com.example.metame_backend.domain.diary.support.FakeMetacogTriggerRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MetacogTriggerService 단위 테스트")
class MetacogTriggerServiceTest {

    // DailyRecordRepositoryPort, DiaryAIPort는 부수 의존성(기록 소유권 조회 / AI 인사이트 생성)이라 mock 처리.
    // 테스트 대상 저장소(MetacogTriggerRepositoryPort)만 인메모리 Fake 사용.
    @Mock private DailyRecordRepositoryPort dailyRecordRepository;
    @Mock private DiaryAIPort diaryAIPort;

    private FakeMetacogTriggerRepository metacogTriggerRepository;
    private MetacogTriggerService metacogTriggerService;

    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        metacogTriggerRepository = new FakeMetacogTriggerRepository();
        metacogTriggerService = new MetacogTriggerService(metacogTriggerRepository, dailyRecordRepository, diaryAIPort,
                java.time.Clock.systemDefaultZone());
    }

    private DailyRecord savedRecord(UUID ownerId) {
        return DailyRecord.builder()
                .recordId(UUID.randomUUID())
                .userId(ownerId)
                .recordedDate(LocalDate.now())
                .build();
    }

    /** 예측값 80 / 60분 / 70으로 저장된 PREDICTED 트리거 */
    private MetacogTrigger savedTrigger(UUID ownerId, UUID recordId) {
        MetacogTrigger trigger = MetacogTrigger.builder()
                .userId(ownerId)
                .recordId(recordId)
                .domain(MetacogDomain.STUDY)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .build();
        return metacogTriggerRepository.save(trigger);
    }

    private MetacogTrigger savedCompletedTrigger(UUID ownerId, MetacogDomain domain,
                                                 double actualScore, double actualTimeMin, double actualSatisfaction) {
        MetacogTrigger trigger = MetacogTrigger.builder()
                .userId(ownerId)
                .recordId(UUID.randomUUID())
                .domain(domain)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .build();
        trigger = metacogTriggerRepository.save(trigger);
        return metacogTriggerRepository.save(trigger.submitResult(actualScore, actualTimeMin, actualSatisfaction));
    }

    @Nested
    @DisplayName("트리거 생성 (트리거할 요소 선택)")
    class CreateMetacogTrigger {

        @Test
        @DisplayName("본인 소유의 기록이면 예측값으로 PREDICTED 트리거가 생성되고 소유자가 저장된다")
        void success() {
            DailyRecord record = savedRecord(userId);
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));

            CreateMetacogTriggerRequest request = new CreateMetacogTriggerRequest(
                    record.getRecordId(), MetacogDomain.STUDY, 80.0, 60.0, 70.0);

            MetacogTriggerResponse response = metacogTriggerService.createMetacogTrigger(userId, request);

            assertThat(response.trigger().recordId()).isEqualTo(record.getRecordId());
            assertThat(response.trigger().domain()).isEqualTo(MetacogDomain.STUDY);
            assertThat(response.trigger().status().name()).isEqualTo("PREDICTED");
            assertThat(response.trigger().predictedScore()).isEqualTo(80.0);
            assertThat(response.trigger().predictedTimeMin()).isEqualTo(60.0);
            assertThat(response.trigger().predictedSatisfaction()).isEqualTo(70.0);
            assertThat(response.trigger().actualScore()).isNull();
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void recordNotFound_throwsException() {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordRepository.findById(recordId)).willReturn(Optional.empty());

            CreateMetacogTriggerRequest request = new CreateMetacogTriggerRequest(
                    recordId, MetacogDomain.STUDY, 80.0, 60.0, 70.0);

            assertThatThrownBy(() -> metacogTriggerService.createMetacogTrigger(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자 소유의 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void otherUsersRecord_throwsException() {
            DailyRecord record = savedRecord(otherUserId);
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));

            CreateMetacogTriggerRequest request = new CreateMetacogTriggerRequest(
                    record.getRecordId(), MetacogDomain.STUDY, 80.0, 60.0, 70.0);

            assertThatThrownBy(() -> metacogTriggerService.createMetacogTrigger(userId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("트리거 결과 제출 (사후 실제 결과 입력)")
    class SubmitMetacogTriggerResult {

        @Test
        @DisplayName("본인 소유의 PREDICTED 트리거면 실제값이 저장되고 COMPLETED 상태와 MAE가 반영된다")
        void success() {
            MetacogTrigger trigger = savedTrigger(userId, UUID.randomUUID());

            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0);

            MetacogTriggerResponse response = metacogTriggerService.submitMetacogTriggerResult(
                    userId, trigger.getTriggerId(), request);

            assertThat(response.trigger().status().name()).isEqualTo("COMPLETED");
            assertThat(response.trigger().actualScore()).isEqualTo(90.0);
            assertThat(response.trigger().actualTimeMin()).isEqualTo(75.0);
            assertThat(response.trigger().actualSatisfaction()).isEqualTo(60.0);
            assertThat(response.trigger().maeScore()).isEqualTo(10.0);
            assertThat(response.trigger().maeTime()).isEqualTo(15.0);
            assertThat(response.trigger().maeSatisfaction()).isEqualTo(10.0);
        }

        @Test
        @DisplayName("이미 COMPLETED인 트리거에 다시 결과를 입력하면 METACOG_TRIGGER_INVALID_STATUS 예외가 발생한다")
        void alreadyCompleted_throwsInvalidStatus() {
            MetacogTrigger trigger = savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 75.0, 60.0);

            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(50.0, 30.0, 40.0);

            assertThatThrownBy(() -> metacogTriggerService.submitMetacogTriggerResult(
                    userId, trigger.getTriggerId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_INVALID_STATUS));
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void triggerNotFound_throwsException() {
            UUID triggerId = UUID.randomUUID();
            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0);

            assertThatThrownBy(() -> metacogTriggerService.submitMetacogTriggerResult(userId, triggerId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 트리거면 존재를 드러내지 않도록 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void otherUsersTrigger_throwsNotFound() {
            MetacogTrigger trigger = savedTrigger(otherUserId, UUID.randomUUID());

            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0);

            assertThatThrownBy(() -> metacogTriggerService.submitMetacogTriggerResult(
                    userId, trigger.getTriggerId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("트리거 리포트 조회 (편차 분석)")
    class GetMetacogTriggerReport {

        @Test
        @DisplayName("본인 소유의 완료 트리거면 부호 있는 편차와 인사이트가 포함된 리포트를 반환한다")
        void success() {
            MetacogTrigger trigger = savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 75.0, 60.0);
            given(diaryAIPort.generateMetacogInsight(any())).willReturn("report-insight");

            MetacogTriggerReportResponse response = metacogTriggerService.getMetacogTriggerReport(
                    userId, trigger.getTriggerId());

            assertThat(response.trigger().triggerId()).isEqualTo(trigger.getTriggerId());
            assertThat(response.insight()).isEqualTo("report-insight");
            // 점수: 90 - 80 = +10점, 시간: (75 - 60) / 60 = +25%, 만족도: 60 - 70 = -10점
            assertThat(response.deviation().scorePts()).isEqualTo(10.0);
            assertThat(response.deviation().timePct()).isEqualTo(25.0);
            assertThat(response.deviation().satisfactionPts()).isEqualTo(-10.0);
        }

        @Test
        @DisplayName("아직 결과가 없는 트리거면 편차 없이 리포트를 반환한다")
        void predicted_returnsWithoutDeviation() {
            MetacogTrigger trigger = savedTrigger(userId, UUID.randomUUID());
            given(diaryAIPort.generateMetacogInsight(any())).willReturn("pending");

            MetacogTriggerReportResponse response = metacogTriggerService.getMetacogTriggerReport(
                    userId, trigger.getTriggerId());

            assertThat(response.deviation()).isNull();
            assertThat(response.insight()).isEqualTo("pending");
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void triggerNotFound_throwsException() {
            UUID triggerId = UUID.randomUUID();

            assertThatThrownBy(() -> metacogTriggerService.getMetacogTriggerReport(userId, triggerId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 트리거면 METACOG_TRIGGER_NOT_FOUND 예외가 발생하고 AI를 호출하지 않는다")
        void otherUsersTrigger_throwsNotFound() {
            MetacogTrigger trigger = savedCompletedTrigger(otherUserId, MetacogDomain.STUDY, 90.0, 75.0, 60.0);

            assertThatThrownBy(() -> metacogTriggerService.getMetacogTriggerReport(userId, trigger.getTriggerId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
            verify(diaryAIPort, never()).generateMetacogInsight(any());
        }
    }

    @Nested
    @DisplayName("영역별 편차 누적 조회")
    class GetMetacogDeviations {

        @Test
        @DisplayName("domain을 생략하면 전체 영역을 반환하고, 완료된 트리거만 포함하며 다른 사용자의 데이터는 제외한다")
        void all_onlyCompletedOfOwner() {
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 60.0, 70.0);
            savedCompletedTrigger(userId, MetacogDomain.WORK, 70.0, 60.0, 70.0);
            savedCompletedTrigger(otherUserId, MetacogDomain.STUDY, 10.0, 60.0, 70.0);
            savedTrigger(userId, UUID.randomUUID()); // PREDICTED는 제외

            MetacogDeviationsResponse response = metacogTriggerService.getMetacogDeviations(userId, null, null, null, null, null);

            assertThat(response.domains()).hasSize(MetacogDomain.values().length);
            MetacogDeviationsResponse.DomainSeries study = seriesOf(response, MetacogDomain.STUDY);
            assertThat(study.completedCount()).isEqualTo(1);
            assertThat(study.points().get(0).deviation().scorePts()).isEqualTo(10.0);
            assertThat(seriesOf(response, MetacogDomain.HOBBY).completedCount()).isZero();
        }

        @Test
        @DisplayName("domain을 지정하면 해당 영역만 반환한다")
        void filteredByDomain() {
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 60.0, 70.0);
            savedCompletedTrigger(userId, MetacogDomain.WORK, 70.0, 60.0, 70.0);

            MetacogDeviationsResponse response = metacogTriggerService.getMetacogDeviations(userId, MetacogDomain.WORK, null, null, null, null);

            assertThat(response.domains()).hasSize(1);
            assertThat(response.domains().get(0).domain()).isEqualTo(MetacogDomain.WORK);
            assertThat(response.domains().get(0).completedCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("누적 평균은 생성 순서대로 시작부터의 부호 있는 편차 평균이다")
        void cumulativeAverage() {
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 60.0, 70.0); // 점수 +10
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 70.0, 60.0, 70.0); // 점수 -10

            MetacogDeviationsResponse.DomainSeries study =
                    seriesOf(metacogTriggerService.getMetacogDeviations(userId, MetacogDomain.STUDY, null, null, null, null), MetacogDomain.STUDY);

            assertThat(study.points()).hasSize(2);
            assertThat(study.points().get(0).cumulativeAverage().scorePts()).isEqualTo(10.0);
            assertThat(study.points().get(1).cumulativeAverage().scorePts()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("같은 방향 편차가 최근 5회 중 3회 이상이면 패턴으로 언어화한다")
        void patternDetected() {
            // 점수 +10(과소 예측), 시간 +25%(과소 예측), 만족도 -10(과대 예측) 를 5회 반복
            for (int i = 0; i < 5; i++) {
                savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 75.0, 60.0);
            }

            MetacogDeviationsResponse.DomainSeries study =
                    seriesOf(metacogTriggerService.getMetacogDeviations(userId, MetacogDomain.STUDY, null, null, null, null), MetacogDomain.STUDY);

            assertThat(study.patterns()).hasSize(3);
            MetacogDeviationsResponse.Pattern score = study.patterns().stream()
                    .filter(p -> p.metric() == MetacogMetric.SCORE).findFirst().orElseThrow();
            assertThat(score.direction()).isEqualTo(DeviationDirection.UNDER_PREDICTED);
            assertThat(score.count()).isEqualTo(5);
            assertThat(score.windowSize()).isEqualTo(5);
            assertThat(score.message()).isEqualTo("[학업] 점수 과소 예측 패턴: 최근 5회 중 5회");
        }

        @Test
        @DisplayName("같은 방향 편차가 3회 미만이면 패턴이 없다")
        void noPatternWhenBelowThreshold() {
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 60.0, 70.0);
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 70.0, 60.0, 70.0);
            savedCompletedTrigger(userId, MetacogDomain.STUDY, 90.0, 60.0, 70.0);

            MetacogDeviationsResponse.DomainSeries study =
                    seriesOf(metacogTriggerService.getMetacogDeviations(userId, MetacogDomain.STUDY, null, null, null, null), MetacogDomain.STUDY);

            assertThat(study.patterns()).isEmpty();
        }

        private MetacogDeviationsResponse.DomainSeries seriesOf(MetacogDeviationsResponse response, MetacogDomain domain) {
            List<MetacogDeviationsResponse.DomainSeries> matched = response.domains().stream()
                    .filter(s -> s.domain() == domain).toList();
            assertThat(matched).hasSize(1);
            return matched.get(0);
        }
    }
}
