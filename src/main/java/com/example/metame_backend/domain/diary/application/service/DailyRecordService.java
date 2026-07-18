package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyRecordService implements DailyRecordUseCase {

    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final DailyQuestionRepositoryPort dailyQuestionRepository;
    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final DiaryAIPort diaryAIPort;
    private final MetacognitionAnalysisService metacognitionAnalysisService;

    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();
    private static final Random RANDOM = new SecureRandom();

    @Override
    @Transactional
    public DailyRecordDetailResponse createDailyRecord(UUID userId, CreateDailyRecordRequest request) {
        if (dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, LocalDate.now())) {
            throw new BusinessException(ErrorCode.DIARY_RECORD_ALREADY_EXISTS);
        }

        DailyRecordEntity record = DailyRecordEntity.builder()
                .userId(userId)
                .build();
        record = dailyRecordRepository.save(record);

        QuestionType questionType = QUESTION_TYPES[RANDOM.nextInt(QUESTION_TYPES.length)];
        String questionText = diaryAIPort.generateDailyQuestion(questionType, null);

        int depthScore = DailyQuestion.calculateDepthScore(request.userAnswer());

        DailyQuestionEntity question = DailyQuestionEntity.builder()
                .recordId(record.getRecordId())
                .questionType(questionType)
                .questionText(questionText)
                .answerType(request.resolvedAnswerType())
                .userAnswer(request.userAnswer())
                .emotionTag(request.emotionTag())
                .sceneDescription(request.sceneDescription())
                .isMyselfMoment(Boolean.TRUE.equals(request.isMyselfMoment()))
                .myselfMomentDesc(request.myselfMomentDesc())
                .depthScore(depthScore)
                .build();
        question.setUserAnswerTagsList(request.userAnswerTags());
        dailyQuestionRepository.save(question);
        MetacognitionSummary metacognition = metacognitionAnalysisService.analyzeAndSave(
                userId,
                record.getRecordId(),
                MetacognitionSourceType.DAILY_QUESTION,
                question.getQuestionId(),
                request.userAnswer()
        );

        log.info("DailyRecord created: userId={}, recordId={}", userId, record.getRecordId());
        return DailyRecordDetailResponse.of(
                record,
                List.of(question),
                List.of(),
                Map.of(question.getQuestionId(), metacognition)
        );
    }

    @Override
    public DailyRecordListResponse listDailyRecords(UUID userId, int page, int size,
                                                     LocalDate startDate, LocalDate endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize);

        Page<DailyRecordEntity> recordPage;
        if (startDate != null || endDate != null) {
            LocalDateTime startAt = startDate != null
                    ? startDate.atStartOfDay()
                    : LocalDateTime.of(2000, 1, 1, 0, 0);
            LocalDateTime endAt = endDate != null
                    ? endDate.atTime(LocalTime.MAX)
                    : LocalDateTime.now();
            recordPage = dailyRecordRepository
                    .findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, startAt, endAt, pageable);
        } else {
            recordPage = dailyRecordRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        return DailyRecordListResponse.of(recordPage);
    }

    @Override
    public DailyRecordDetailResponse getDailyRecord(UUID userId, UUID recordId) {
        DailyRecordEntity record = findRecord(recordId, userId);
        List<DailyQuestionEntity> questions = dailyQuestionRepository.findByRecordId(recordId);
        List<MetacogTriggerEntity> triggers = metacogTriggerRepository.findByRecordId(recordId);
        return DailyRecordDetailResponse.of(record, questions, triggers, getMetacognitionByQuestionId(questions));
    }

    @Override
    @Transactional
    public DailyRecordDetailResponse updateDailyRecord(UUID userId, UUID recordId, UpdateDailyRecordRequest request) {
        DailyRecordEntity record = findRecord(recordId, userId);
        List<DailyQuestionEntity> questions = dailyQuestionRepository.findByRecordId(recordId);

        if (!questions.isEmpty()) {
            DailyQuestionEntity question = questions.get(0);
            String userAnswer = request.userAnswer() != null ? request.userAnswer() : question.getUserAnswer();
            int depthScore = DailyQuestion.calculateDepthScore(userAnswer);

            question.updateAnswer(
                    request.answerType() != null ? request.answerType() : question.getAnswerType(),
                    userAnswer,
                    request.userAnswerTags() != null ? request.userAnswerTags() : question.getUserAnswerTagsList(),
                    request.emotionTag() != null ? request.emotionTag() : question.getEmotionTag(),
                    request.sceneDescription() != null ? request.sceneDescription() : question.getSceneDescription(),
                    request.isMyselfMoment() != null ? request.isMyselfMoment() : question.isMyselfMoment(),
                    request.myselfMomentDesc() != null ? request.myselfMomentDesc() : question.getMyselfMomentDesc(),
                    depthScore
            );
            dailyQuestionRepository.save(question);
            metacognitionAnalysisService.analyzeAndSave(
                    userId,
                    recordId,
                    MetacognitionSourceType.DAILY_QUESTION,
                    question.getQuestionId(),
                    userAnswer
            );
        }

        List<MetacogTriggerEntity> triggers = metacogTriggerRepository.findByRecordId(recordId);
        return DailyRecordDetailResponse.of(record, questions, triggers, getMetacognitionByQuestionId(questions));
    }

    @Override
    @Transactional
    public void deleteDailyRecord(UUID userId, UUID recordId) {
        DailyRecordEntity record = findRecord(recordId, userId);
        dailyRecordRepository.delete(record);
        log.info("DailyRecord deleted: userId={}, recordId={}", userId, recordId);
    }

    private DailyRecordEntity findRecord(UUID recordId, UUID userId) {
        DailyRecordEntity record = dailyRecordRepository.findById(recordId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return record;
    }

    private Map<UUID, MetacognitionSummary> getMetacognitionByQuestionId(List<DailyQuestionEntity> questions) {
        return questions.stream()
                .collect(Collectors.toMap(
                        DailyQuestionEntity::getQuestionId,
                        question -> metacognitionAnalysisService.getSourceSummary(
                                MetacognitionSourceType.DAILY_QUESTION,
                                question.getQuestionId()
                        )
                ));
    }
}
