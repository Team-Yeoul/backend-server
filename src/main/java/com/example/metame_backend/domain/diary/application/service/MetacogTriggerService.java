package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerDetailResponse;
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
public class MetacogTriggerService implements MetacogTriggerUseCase {

    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final DiaryAIPort diaryAIPort;

    @Override
    @Transactional
    public MetacogTriggerDetailResponse createMetacogTrigger(UUID userId, CreateMetacogTriggerRequest request) {
        dailyRecordRepository.findById(request.recordId())
                .filter(r -> r.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));

        MetacogTriggerEntity trigger = MetacogTriggerEntity.builder()
                .recordId(request.recordId())
                .domain(request.domain())
                .predictedScore(request.predictedScore())
                .predictedTimeMin(request.predictedTimeMin())
                .predictedSatisfaction(request.predictedSatisfaction())
                .build();
        trigger = metacogTriggerRepository.save(trigger);

        log.info("MetacogTrigger created: userId={}, triggerId={}", userId, trigger.getTriggerId());
        return MetacogTriggerDetailResponse.of(trigger, null);
    }

    @Override
    @Transactional
    public MetacogTriggerDetailResponse submitMetacogTriggerResult(UUID userId, UUID triggerId,
                                                                     SubmitMetacogTriggerResultRequest request) {
        MetacogTriggerEntity trigger = findTrigger(triggerId, userId);
        trigger.submitResult(request.actualScore(), request.actualTimeMin(), request.actualSatisfaction());
        trigger = metacogTriggerRepository.save(trigger);

        String insight = diaryAIPort.generateMetacogInsight(trigger.toDomain());
        log.info("MetacogTrigger result submitted: triggerId={}", triggerId);
        return MetacogTriggerDetailResponse.of(trigger, insight);
    }

    @Override
    public MetacogTriggerDetailResponse getMetacogTriggerReport(UUID userId, UUID triggerId) {
        MetacogTriggerEntity trigger = findTrigger(triggerId, userId);
        String insight = diaryAIPort.generateMetacogInsight(trigger.toDomain());
        return MetacogTriggerDetailResponse.of(trigger, insight);
    }

    private MetacogTriggerEntity findTrigger(UUID triggerId, UUID userId) {
        MetacogTriggerEntity trigger = metacogTriggerRepository.findById(triggerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

        DailyRecordEntity record = dailyRecordRepository.findById(trigger.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return trigger;
    }
}
