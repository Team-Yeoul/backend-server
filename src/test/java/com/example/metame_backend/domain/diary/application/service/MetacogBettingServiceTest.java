package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogBettingRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogBettingResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogBettingResponse;
import com.example.metame_backend.domain.diary.support.FakeMetacogBettingRepository;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("MetacogBettingService 단위 테스트")
class MetacogBettingServiceTest {

    // 실제 외부 경계(트리거/기록 저장소는 다른 도메인 서비스가 소유, AI 호출은 진짜 외부 경계) -> mock
    @Mock private MetacogTriggerRepositoryPort metacogTriggerRepository;
    @Mock private DailyRecordRepositoryPort dailyRecordRepository;
    @Mock private DiaryAIPort diaryAIPort;

    // 이 서비스가 직접 소유하는 저장소 -> fake
    private FakeMetacogBettingRepository metacogBettingRepository;

    private MetacogBettingService metacogBettingService;

    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        metacogBettingRepository = new FakeMetacogBettingRepository();
        metacogBettingService = new MetacogBettingService(
                metacogBettingRepository, metacogTriggerRepository, dailyRecordRepository, diaryAIPort);
    }

    private DailyRecord dailyRecord(UUID recordId, UUID ownerId) {
        return DailyRecord.builder()
                .recordId(recordId)
                .userId(ownerId)
                .createdAt(LocalDateTime.now())
                .recordedDate(LocalDate.now())
                .build();
    }

    private MetacogTrigger trigger(UUID triggerId, UUID recordId) {
        return MetacogTrigger.builder()
                .triggerId(triggerId)
                .recordId(recordId)
                .domain(MetacogDomain.STUDY)
                .status(TriggerStatus.PREDICTED)
                .predictedScore(80.0)
                .predictedTimeMin(60.0)
                .predictedSatisfaction(70.0)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private MetacogTrigger completedTrigger(UUID triggerId, UUID recordId) {
        return trigger(triggerId, recordId).submitResult(80.0, 60.0, 70.0);
    }

    private MetacogBetting savedBetting(UUID triggerId, UUID ownerId, int bettingCoin) {
        return metacogBettingRepository.save(MetacogBetting.builder()
                .triggerId(triggerId)
                .userId(ownerId)
                .bettingCoin(bettingCoin)
                .build());
    }

    @Nested
    @DisplayName("베팅 생성")
    class CreateMetacogBetting {

        @Test
        @DisplayName("트리거 소유자가 베팅을 생성하면 저장되고 응답이 반환된다")
        void success() {
            UUID recordId = UUID.randomUUID();
            UUID triggerId = UUID.randomUUID();
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(trigger(triggerId, recordId)));
            given(dailyRecordRepository.findById(recordId))
                    .willReturn(Optional.of(dailyRecord(recordId, userId)));

            MetacogBettingResponse response = metacogBettingService.createMetacogBetting(
                    userId, new CreateMetacogBettingRequest(triggerId, 100));

            assertThat(response.betting().bettingId()).isNotNull();
            assertThat(response.betting().triggerId()).isEqualTo(triggerId);
            assertThat(response.betting().bettingCoin()).isEqualTo(100);
            assertThat(response.betting().errorMargin()).isNull();
            assertThat(response.betting().isBankrupt()).isNull();
            assertThat(response.betting().rewardCoin()).isNull();
        }

        @Test
        @DisplayName("존재하지 않는 트리거면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void triggerNotFound_throwsException() {
            UUID triggerId = UUID.randomUUID();
            given(metacogTriggerRepository.findByIdForUpdate(triggerId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> metacogBettingService.createMetacogBetting(
                    userId, new CreateMetacogBettingRequest(triggerId, 100)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 트리거면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다 (소유자 검증)")
        void notOwner_throwsTriggerNotFoundException() {
            UUID recordId = UUID.randomUUID();
            UUID triggerId = UUID.randomUUID();
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(trigger(triggerId, recordId)));
            given(dailyRecordRepository.findById(recordId))
                    .willReturn(Optional.of(dailyRecord(recordId, otherUserId)));

            assertThatThrownBy(() -> metacogBettingService.createMetacogBetting(
                    userId, new CreateMetacogBettingRequest(triggerId, 100)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }

        @Test
        @DisplayName("트리거에 연결된 기록이 존재하지 않으면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void recordMissing_throwsTriggerNotFoundException() {
            UUID recordId = UUID.randomUUID();
            UUID triggerId = UUID.randomUUID();
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(trigger(triggerId, recordId)));
            given(dailyRecordRepository.findById(recordId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> metacogBettingService.createMetacogBetting(
                    userId, new CreateMetacogBettingRequest(triggerId, 100)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }
        @Test
        @DisplayName("트리거가 이미 결과 단계(COMPLETED)면 METACOG_BETTING_TRIGGER_NOT_PREDICTED이고 베팅을 저장하지 않는다")
        void completedTrigger_isRejectedAndNotSaved() {
            UUID recordId = UUID.randomUUID();
            UUID triggerId = UUID.randomUUID();
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(completedTrigger(triggerId, recordId)));
            given(dailyRecordRepository.findById(recordId))
                    .willReturn(Optional.of(dailyRecord(recordId, userId)));

            assertThatThrownBy(() -> metacogBettingService.createMetacogBetting(
                    userId, new CreateMetacogBettingRequest(triggerId, 100)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_BETTING_TRIGGER_NOT_PREDICTED));
            assertThat(metacogBettingRepository.existsByTriggerId(triggerId)).isFalse();
        }
    }

    @Nested
    @DisplayName("베팅 결과 제출")
    class SubmitMetacogBettingResult {

        @Test
        @DisplayName("오차율이 10% 이하면 성공으로 판정되어 보상 코인이 지급된다")
        void lowErrorMargin_succeedsAndGrantsReward() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting betting = savedBetting(triggerId, userId, 100);
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(trigger(triggerId, UUID.randomUUID())));
            given(diaryAIPort.calculateBettingErrorMargin(any())).willReturn(5.0);

            MetacogBettingResponse response = metacogBettingService.submitMetacogBettingResult(
                    userId, betting.getBettingId(),
                    new SubmitMetacogBettingResultRequest(85.0, 65.0, 75.0));

            assertThat(response.betting().errorMargin()).isEqualTo(5.0);
            assertThat(response.betting().isBankrupt()).isFalse();
            assertThat(response.betting().rewardCoin()).isEqualTo(150);
        }

        @Test
        @DisplayName("오차율이 10%를 초과하면 파산 처리되어 보상 코인이 0이 된다")
        void highErrorMargin_isBankruptWithNoReward() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting betting = savedBetting(triggerId, userId, 100);
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(trigger(triggerId, UUID.randomUUID())));
            given(diaryAIPort.calculateBettingErrorMargin(any())).willReturn(50.0);

            MetacogBettingResponse response = metacogBettingService.submitMetacogBettingResult(
                    userId, betting.getBettingId(),
                    new SubmitMetacogBettingResultRequest(10.0, 10.0, 10.0));

            assertThat(response.betting().errorMargin()).isEqualTo(50.0);
            assertThat(response.betting().isBankrupt()).isTrue();
            assertThat(response.betting().rewardCoin()).isEqualTo(0);
        }

        @Test
        @DisplayName("존재하지 않는 베팅이면 METACOG_BETTING_NOT_FOUND 예외가 발생한다")
        void bettingNotFound_throwsException() {
            UUID bettingId = UUID.randomUUID();

            assertThatThrownBy(() -> metacogBettingService.submitMetacogBettingResult(
                    userId, bettingId, new SubmitMetacogBettingResultRequest(10.0, 10.0, 10.0)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_BETTING_NOT_FOUND));
        }

        // 참고: 서비스 코드는 소유자가 다른 베팅에 대해 별도의 FORBIDDEN 에러코드를 쓰지 않고,
        // findById(bettingId).filter(b -> b.getUserId().equals(userId)) 로 필터링하여
        // "찾을 수 없음"과 동일하게 METACOG_BETTING_NOT_FOUND 로 처리한다 (존재 여부 노출 방지).
        @Test
        @DisplayName("다른 사용자의 베팅에 접근하면 METACOG_BETTING_NOT_FOUND 예외가 발생한다 (소유자 검증)")
        void notOwner_throwsBettingNotFoundException() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting betting = savedBetting(triggerId, otherUserId, 100);

            assertThatThrownBy(() -> metacogBettingService.submitMetacogBettingResult(
                    userId, betting.getBettingId(), new SubmitMetacogBettingResultRequest(10.0, 10.0, 10.0)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_BETTING_NOT_FOUND));
        }

        @Test
        @DisplayName("베팅에 연결된 트리거가 존재하지 않으면 METACOG_TRIGGER_NOT_FOUND 예외가 발생한다")
        void triggerNotFound_throwsException() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting betting = savedBetting(triggerId, userId, 100);
            given(metacogTriggerRepository.findByIdForUpdate(triggerId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> metacogBettingService.submitMetacogBettingResult(
                    userId, betting.getBettingId(), new SubmitMetacogBettingResultRequest(10.0, 10.0, 10.0)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }

        @Test
        @DisplayName("이미 정산된 베팅을 다시 정산하면 METACOG_BETTING_ALREADY_SETTLED이고 트리거를 건드리지 않는다")
        void alreadySettledBetting_isRejectedWithoutTouchingTrigger() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting settled = metacogBettingRepository.save(MetacogBetting.builder()
                    .triggerId(triggerId).userId(userId).bettingCoin(100)
                    .errorMargin(5.0).isBankrupt(false).rewardCoin(150).build());

            assertThatThrownBy(() -> metacogBettingService.submitMetacogBettingResult(
                    userId, settled.getBettingId(), new SubmitMetacogBettingResultRequest(85.0, 65.0, 75.0)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_BETTING_ALREADY_SETTLED));
            verifyNoInteractions(metacogTriggerRepository, diaryAIPort);
        }

        @Test
        @DisplayName("트리거가 이미 COMPLETED면 베팅 정산이 트리거 결과를 덮어쓰지 않고 TRIGGER_NOT_PREDICTED로 거절한다")
        void completedTrigger_blocksBettingSettlementAndKeepsTriggerResult() {
            UUID triggerId = UUID.randomUUID();
            MetacogBetting betting = savedBetting(triggerId, userId, 100);
            given(metacogTriggerRepository.findByIdForUpdate(triggerId))
                    .willReturn(Optional.of(completedTrigger(triggerId, UUID.randomUUID())));

            assertThatThrownBy(() -> metacogBettingService.submitMetacogBettingResult(
                    userId, betting.getBettingId(), new SubmitMetacogBettingResultRequest(10.0, 10.0, 10.0)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_BETTING_TRIGGER_NOT_PREDICTED));
            verify(metacogTriggerRepository, never()).save(any());
            verifyNoInteractions(diaryAIPort);
            assertThat(metacogBettingRepository.findById(betting.getBettingId()).orElseThrow().isSettled()).isFalse();
        }
    }
}
