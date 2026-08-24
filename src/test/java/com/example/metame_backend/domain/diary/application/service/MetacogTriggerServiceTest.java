package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerDetailResponse;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("MetacogTriggerService 단위 테스트")
class MetacogTriggerServiceTest {

    // DailyRecordRepositoryPort, DiaryAIPort는 이 서비스의 부수 의존성(소유권 조회 / AI 인사이트 생성)이라 mock 처리.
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
        metacogTriggerService = new MetacogTriggerService(metacogTriggerRepository, dailyRecordRepository, diaryAIPort);
    }

    private DailyRecord savedRecord(UUID ownerId) {
        return DailyRecord.builder()
                .recordId(UUID.randomUUID())
                .userId(ownerId)
                .recordedDate(LocalDate.now())
                .build();
    }

    private MetacogTrigger savedTrigger(UUID recordId) {
        MetacogTrigger trigger = MetacogTrigger.builder()
                .recordId(recordId)
                .domain(MetacogDomain.STUDY)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .build();
        return metacogTriggerRepository.save(trigger);
    }

    @Nested
    @DisplayName("트리거 생성 (트리거할 요소 선택)")
    class CreateMetacogTrigger {

        @Test
        @DisplayName("본인 소유의 기록이면 예측값으로 트리거가 생성된다")
        void success() {
            DailyRecord record = savedRecord(userId);
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));

            CreateMetacogTriggerRequest request = new CreateMetacogTriggerRequest(
                    record.getRecordId(), MetacogDomain.STUDY, 80.0, 60.0, 70.0);

            MetacogTriggerDetailResponse response = metacogTriggerService.createMetacogTrigger(userId, request);

            assertThat(response.trigger().recordId()).isEqualTo(record.getRecordId());
            assertThat(response.trigger().domain()).isEqualTo(MetacogDomain.STUDY);
            assertThat(response.trigger().predictedScore()).isEqualTo(80.0);
            assertThat(response.trigger().predictedTimeMin()).isEqualTo(60.0);
            assertThat(response.trigger().predictedSatisfaction()).isEqualTo(70.0);
            assertThat(response.insight()).isNull();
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
        @DisplayName("본인 소유의 트리거면 실제값이 저장되고 편차(MAE)가 계산되며 인사이트가 반환된다")
        void success() {
            DailyRecord record = savedRecord(userId);
            MetacogTrigger trigger = savedTrigger(record.getRecordId());
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));
            given(diaryAIPort.generateMetacogInsight(any())).willReturn("insight-text");

            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0);

            MetacogTriggerDetailResponse response = metacogTriggerService.submitMetacogTriggerResult(
                    userId, trigger.getTriggerId(), request);

            assertThat(response.trigger().actualScore()).isEqualTo(90.0);
            assertThat(response.trigger().actualTimeMin()).isEqualTo(75.0);
            assertThat(response.trigger().actualSatisfaction()).isEqualTo(60.0);
            assertThat(response.trigger().maeScore()).isEqualTo(10.0);
            assertThat(response.trigger().maeTime()).isEqualTo(15.0);
            assertThat(response.trigger().maeSatisfaction()).isEqualTo(10.0);
            assertThat(response.insight()).isEqualTo("insight-text");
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
        @DisplayName("다른 사용자의 트리거에 접근하면 FORBIDDEN 예외가 발생한다")
        void otherUsersTrigger_throwsForbidden() {
            DailyRecord record = savedRecord(otherUserId);
            MetacogTrigger trigger = savedTrigger(record.getRecordId());
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));

            SubmitMetacogTriggerResultRequest request =
                    new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0);

            assertThatThrownBy(() -> metacogTriggerService.submitMetacogTriggerResult(
                    userId, trigger.getTriggerId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("트리거 리포트 조회 (편차 분석)")
    class GetMetacogTriggerReport {

        @Test
        @DisplayName("본인 소유의 트리거면 인사이트가 포함된 리포트를 반환한다")
        void success() {
            DailyRecord record = savedRecord(userId);
            MetacogTrigger trigger = savedTrigger(record.getRecordId());
            trigger = metacogTriggerRepository.save(trigger.submitResult(90.0, 75.0, 60.0));
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));
            given(diaryAIPort.generateMetacogInsight(any())).willReturn("report-insight");

            MetacogTriggerDetailResponse response = metacogTriggerService.getMetacogTriggerReport(
                    userId, trigger.getTriggerId());

            assertThat(response.trigger().triggerId()).isEqualTo(trigger.getTriggerId());
            assertThat(response.insight()).isEqualTo("report-insight");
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
        @DisplayName("다른 사용자의 트리거에 접근하면 FORBIDDEN 예외가 발생한다")
        void otherUsersTrigger_throwsForbidden() {
            DailyRecord record = savedRecord(otherUserId);
            MetacogTrigger trigger = savedTrigger(record.getRecordId());
            given(dailyRecordRepository.findById(record.getRecordId())).willReturn(Optional.of(record));

            assertThatThrownBy(() -> metacogTriggerService.getMetacogTriggerReport(userId, trigger.getTriggerId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }

        @Test
        @DisplayName("트리거에 연결된 기록이 삭제되었으면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void recordMissing_throwsException() {
            MetacogTrigger trigger = savedTrigger(UUID.randomUUID());
            given(dailyRecordRepository.findById(trigger.getRecordId())).willReturn(Optional.empty());

            assertThatThrownBy(() -> metacogTriggerService.getMetacogTriggerReport(userId, trigger.getTriggerId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }
    }
}
