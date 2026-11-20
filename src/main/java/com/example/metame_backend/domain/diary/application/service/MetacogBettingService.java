package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MetacogBettingUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogBettingRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogBettingRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogBettingResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogBettingResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 메타인지 베팅 서비스.
 *
 * 우선순위 규칙: 베팅은 메타인지 트리거보다 낮다. 트리거가 이미 결과 단계(COMPLETED)에 들어갔으면
 * 베팅은 거절되며, 베팅 정산이 트리거 결과를 덮어쓰지 않는다.
 * 잠금 순서: 베팅 정산은 베팅 행을 먼저, 트리거 행을 나중에 잠근다. 트리거 결과 입력은 트리거 행만 잠근다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MetacogBettingService implements MetacogBettingUseCase {

    private final MetacogBettingRepositoryPort metacogBettingRepository;
    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final DiaryAIPort diaryAIPort;

    @Override
    @Transactional
    public MetacogBettingResponse createMetacogBetting(UUID userId, CreateMetacogBettingRequest request) {
        // 트리거 행을 잠가, 확인과 베팅 생성 사이에 트리거 결과 입력이 끼어드는 것을 막는다.
        MetacogTrigger trigger = metacogTriggerRepository.findByIdForUpdate(request.triggerId())
                .filter(t -> isTriggerOwner(t, userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        if (trigger.getStatus() != TriggerStatus.PREDICTED) {
            throw new BusinessException(ErrorCode.METACOG_BETTING_TRIGGER_NOT_PREDICTED);
        }

        MetacogBetting betting = MetacogBetting.builder()
                .triggerId(trigger.getTriggerId())
                .userId(userId)
                .bettingCoin(request.bettingCoin())
                .build();
        betting = metacogBettingRepository.save(betting);

        log.info("MetacogBetting created: userId={}, bettingId={}", userId, betting.getBettingId());
        return MetacogBettingResponse.of(betting);
    }

    @Override
    @Transactional
    public MetacogBettingResponse submitMetacogBettingResult(UUID userId, UUID bettingId,
                                                               SubmitMetacogBettingResultRequest request) {
        // 베팅 행을 잠가 같은 베팅의 동시 정산을 직렬화한다. 두 번째 요청은 첫 커밋 후 ALREADY_SETTLED가 된다.
        MetacogBetting betting = metacogBettingRepository.findByIdForUpdate(bettingId)
                .filter(b -> b.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_BETTING_NOT_FOUND));
        if (betting.isSettled()) {
            throw new BusinessException(ErrorCode.METACOG_BETTING_ALREADY_SETTLED);
        }

        // 트리거 행을 잠가 트리거 결과 입력과 겹치지 않게 한다. 이미 COMPLETED면 트리거 결과를 덮어쓰지 않고 거절한다.
        MetacogTrigger trigger = metacogTriggerRepository.findByIdForUpdate(betting.getTriggerId())
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        if (trigger.getStatus() != TriggerStatus.PREDICTED) {
            throw new BusinessException(ErrorCode.METACOG_BETTING_TRIGGER_NOT_PREDICTED);
        }

        trigger = trigger.submitResult(request.actualScore(), request.actualTimeMin(), request.actualSatisfaction());
        metacogTriggerRepository.save(trigger);

        double errorMargin = diaryAIPort.calculateBettingErrorMargin(trigger);
        boolean isBankrupt = !MetacogBetting.isSuccess(errorMargin);
        int rewardCoin = MetacogBetting.calculateRewardCoin(betting.getBettingCoin(), errorMargin);

        betting = metacogBettingRepository.save(betting.submitResult(errorMargin, isBankrupt, rewardCoin));

        log.info("MetacogBetting result submitted: bettingId={}, isBankrupt={}, rewardCoin={}",
                bettingId, isBankrupt, rewardCoin);
        return MetacogBettingResponse.of(betting);
    }

    private boolean isTriggerOwner(MetacogTrigger trigger, UUID userId) {
        return dailyRecordRepository.findById(trigger.getRecordId())
                .map(record -> record.getUserId().equals(userId))
                .orElse(false);
    }
}
