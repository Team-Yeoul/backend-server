package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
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

        MetacogTrigger trigger = MetacogTrigger.builder()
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
        MetacogTrigger trigger = findTrigger(triggerId, userId);
        trigger = metacogTriggerRepository.save(
                trigger.submitResult(request.actualScore(), request.actualTimeMin(), request.actualSatisfaction()));

        String insight = diaryAIPort.generateMetacogInsight(trigger);
        log.info("MetacogTrigger result submitted: triggerId={}", triggerId);
        return MetacogTriggerDetailResponse.of(trigger, insight);
    }

    @Override
    public MetacogTriggerDetailResponse getMetacogTriggerReport(UUID userId, UUID triggerId) {
        MetacogTrigger trigger = findTrigger(triggerId, userId);
        String insight = diaryAIPort.generateMetacogInsight(trigger);
        return MetacogTriggerDetailResponse.of(trigger, insight);
    }

    private MetacogTrigger findTrigger(UUID triggerId, UUID userId) {
        MetacogTrigger trigger = metacogTriggerRepository.findById(triggerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

        DailyRecord record = dailyRecordRepository.findById(trigger.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return trigger;
    }
}
