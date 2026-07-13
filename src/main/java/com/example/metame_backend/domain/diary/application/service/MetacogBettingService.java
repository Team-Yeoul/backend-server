package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MetacogBettingUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogBettingRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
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
        MetacogTriggerEntity trigger = metacogTriggerRepository.findById(request.triggerId())
                .filter(t -> isTriggerOwner(t, userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

        MetacogBettingEntity betting = MetacogBettingEntity.builder()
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
        MetacogBettingEntity betting = metacogBettingRepository.findById(bettingId)
                .filter(b -> b.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_BETTING_NOT_FOUND));

        MetacogTriggerEntity trigger = metacogTriggerRepository.findById(betting.getTriggerId())
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

        trigger.submitResult(request.actualScore(), request.actualTimeMin(), request.actualSatisfaction());
        metacogTriggerRepository.save(trigger);

        double errorMargin = diaryAIPort.calculateBettingErrorMargin(trigger.toDomain());
        boolean isBankrupt = !MetacogBetting.isSuccess(errorMargin);
        int rewardCoin = MetacogBetting.calculateRewardCoin(betting.getBettingCoin(), errorMargin);

        betting.submitResult(errorMargin, isBankrupt, rewardCoin);
        betting = metacogBettingRepository.save(betting);

        log.info("MetacogBetting result submitted: bettingId={}, isBankrupt={}, rewardCoin={}",
                bettingId, isBankrupt, rewardCoin);
        return MetacogBettingResponse.of(betting);
    }

    private boolean isTriggerOwner(MetacogTriggerEntity trigger, UUID userId) {
        return dailyRecordRepository.findById(trigger.getRecordId())
                .map(record -> record.getUserId().equals(userId))
                .orElse(false);
    }
}
