package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase;
import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase.PreparedDailyRecord;
import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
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
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();
    private static final Random RANDOM = new SecureRandom();

    /**
     * 오늘의 기록을 만든다. 하루(KST 달력일) 1건 원칙이다.
     * 트랜잭션 경계: 외부 AI 호출(질문 생성, 메타인지 분석)은 트랜잭션 밖에서 먼저 수행하고,
     * 기록·질문·태그 저장만 짧은 트랜잭션에서 한꺼번에 커밋한다. AI가 실패하면 아무 행도 남지 않는다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DailyRecordDetailResponse createDailyRecord(UUID userId, CreateDailyRecordRequest request) {
        PreparedDailyRecord prepared = prepareDailyRecord(userId, request);
        return transactionTemplate.execute(status -> saveDailyRecord(userId, request, prepared));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public PreparedDailyRecord prepareDailyRecord(UUID userId, CreateDailyRecordRequest request) {
        LocalDate today = KstTime.today(clock);
        if (dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, today)) {
            throw new BusinessException(ErrorCode.DIARY_RECORD_ALREADY_EXISTS);
        }

        QuestionType questionType = QUESTION_TYPES[RANDOM.nextInt(QUESTION_TYPES.length)];
        String questionText = diaryAIPort.generateDailyQuestion(questionType, null);
        List<MetacognitionTag> tags = metacognitionAnalysisService.analyze(request.userAnswer());
        int depthScore = DailyQuestion.calculateDepthScore(request.userAnswer());
        return new PreparedDailyRecord(today, questionType, questionText, tags, depthScore);
    }

    @Override
    @Transactional
    public DailyRecordDetailResponse saveDailyRecord(UUID userId, CreateDailyRecordRequest request,
                                                     PreparedDailyRecord prepared) {
        // 동시 요청이 같은 날 두 건을 만들지 않도록 한 번 더 확인한다. 최종 보장은 uk_daily_records_user_recorded_date 인덱스다.
        if (dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, prepared.date())) {
            throw new BusinessException(ErrorCode.DIARY_RECORD_ALREADY_EXISTS);
        }
        DailyRecord record = dailyRecordRepository.save(DailyRecord.builder()
                .userId(userId)
                .recordedDate(prepared.date())
                .build());

        DailyQuestion question = DailyQuestion.builder()
                .recordId(record.getRecordId())
                .questionType(prepared.questionType())
                .questionText(prepared.questionText())
                .answerType(request.resolvedAnswerType())
                .userAnswer(request.userAnswer())
                .userAnswerTags(request.userAnswerTags())
                .emotionTag(request.emotionTag())
                .sceneDescription(request.sceneDescription())
                .isMyselfMoment(Boolean.TRUE.equals(request.isMyselfMoment()))
                .myselfMomentDesc(request.myselfMomentDesc())
                .depthScore(prepared.depthScore())
                .build();
        question = dailyQuestionRepository.save(question);
        MetacognitionSummary metacognition = metacognitionAnalysisService.replaceTags(
                userId,
                record.getRecordId(),
                MetacognitionSourceType.DAILY_QUESTION,
                question.getQuestionId(),
                prepared.tags()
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

        Page<DailyRecord> recordPage;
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
        DailyRecord record = findRecord(recordId, userId);
        List<DailyQuestion> questions = dailyQuestionRepository.findByRecordId(recordId);
        List<MetacogTrigger> triggers = metacogTriggerRepository.findByRecordId(recordId);
        return DailyRecordDetailResponse.of(record, questions, triggers, getMetacognitionByQuestionId(questions));
    }

    /**
     * 답변을 수정한다. AI 분석을 먼저 수행하고, 답변 갱신과 태그 교체를 한 트랜잭션에서 한다.
     * AI가 실패하면 기존 답변과 태그는 그대로 남는다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DailyRecordDetailResponse updateDailyRecord(UUID userId, UUID recordId, UpdateDailyRecordRequest request) {
        DailyRecord record = findRecord(recordId, userId);
        List<DailyQuestion> questions = dailyQuestionRepository.findByRecordId(recordId);

        if (!questions.isEmpty()) {
            DailyQuestion snapshot = questions.get(0);
            // AI 분석은 트랜잭션 밖에서 현재 답변 기준으로 수행한다
            String analyzedAnswer = request.userAnswer() != null ? request.userAnswer() : snapshot.getUserAnswer();
            List<MetacognitionTag> tags = metacognitionAnalysisService.analyze(analyzedAnswer);
            // 잠금을 잡고 최신 질문을 다시 읽는다. 분석이 끝나는 동안 답변이 바뀌었으면 태그가 맞지 않으므로 거절한다.
            // 답변이 그대로면 나머지 필드는 최신 값을 기준으로 갱신해 다른 요청의 변경을 덮어쓰지 않는다.
            questions = transactionTemplate.execute(status -> {
                DailyQuestion fresh = dailyQuestionRepository.findByIdForUpdate(snapshot.getQuestionId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
                if (!Objects.equals(fresh.getUserAnswer(), snapshot.getUserAnswer())) {
                    throw new BusinessException(ErrorCode.DAILY_QUESTION_CONFLICT);
                }
                DailyQuestion updated = fresh.updateAnswer(
                        request.answerType() != null ? request.answerType() : fresh.getAnswerType(),
                        analyzedAnswer,
                        request.userAnswerTags() != null ? request.userAnswerTags() : fresh.getUserAnswerTags(),
                        request.emotionTag() != null ? request.emotionTag() : fresh.getEmotionTag(),
                        request.sceneDescription() != null ? request.sceneDescription() : fresh.getSceneDescription(),
                        request.isMyselfMoment() != null ? request.isMyselfMoment() : fresh.isMyselfMoment(),
                        request.myselfMomentDesc() != null ? request.myselfMomentDesc() : fresh.getMyselfMomentDesc(),
                        DailyQuestion.calculateDepthScore(analyzedAnswer)
                );
                // 부모 질문 행을 이미 잠갔으므로 태그 교체는 같은 트랜잭션에서 안전하다(MetacognitionAnalysisService.replaceTags 참고)
                DailyQuestion saved = dailyQuestionRepository.save(updated);
                metacognitionAnalysisService.replaceTags(
                        userId,
                        recordId,
                        MetacognitionSourceType.DAILY_QUESTION,
                        updated.getQuestionId(),
                        tags
                );
                return List.of(saved);
            });
        }

        List<MetacogTrigger> triggers = metacogTriggerRepository.findByRecordId(recordId);
        return DailyRecordDetailResponse.of(record, questions, triggers, getMetacognitionByQuestionId(questions));
    }

    @Override
    @Transactional
    public void deleteDailyRecord(UUID userId, UUID recordId) {
        DailyRecord record = findRecord(recordId, userId);
        dailyRecordRepository.delete(record);
        log.info("DailyRecord deleted: userId={}, recordId={}", userId, recordId);
    }

    private DailyRecord findRecord(UUID recordId, UUID userId) {
        DailyRecord record = dailyRecordRepository.findById(recordId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return record;
    }

    private Map<UUID, MetacognitionSummary> getMetacognitionByQuestionId(List<DailyQuestion> questions) {
        return questions.stream()
                .collect(Collectors.toMap(
                        DailyQuestion::getQuestionId,
                        question -> metacognitionAnalysisService.getSourceSummary(
                                MetacognitionSourceType.DAILY_QUESTION,
                                question.getQuestionId()
                        )
                ));
    }
}
