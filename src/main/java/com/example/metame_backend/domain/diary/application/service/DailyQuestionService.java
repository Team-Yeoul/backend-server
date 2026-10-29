package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyQuestionUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.util.Random;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyQuestionService implements DailyQuestionUseCase {

    private final DailyQuestionRepositoryPort dailyQuestionRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final TailQuestionRepositoryPort tailQuestionRepository;
    private final DiaryAIPort diaryAIPort;
    private final MetacognitionAnalysisService metacognitionAnalysisService;
    private final ObjectMapper objectMapper;

    @Value("${ai.bedrock.flow.daily-question.enabled:false}")
    private boolean dailyQuestionFlowEnabled;
    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();
    private static final Random RANDOM = new SecureRandom();

    @Override
public TodayQuestionResponse getTodayQuestion(UUID userId) {

    QuestionType questionType =
            QUESTION_TYPES[RANDOM.nextInt(QUESTION_TYPES.length)];

    String userContext = null;

    // Flow가 활성화된 경우에만 사용자 기록 조회
    if (dailyQuestionFlowEnabled) {
        try {
            // 1. 최근 사용자 기록 조회
            List<Map<String, Object>> records =
                    loadRecentRecords(userId);

          List<Map<String, Object>> eligibleConditions =
        new ArrayList<>(buildEligibleConditions(records));

    eligibleConditions.addAll(buildGrowthConditions(records));

    eligibleConditions.addAll(
        buildRepeatedPredictionErrorConditions(records)
);

            // 3. 유효한 조건이 있는 경우에만 Flow 입력 생성
            if (!eligibleConditions.isEmpty()) {

                Map<String, Object> dailyContext =
                        new LinkedHashMap<>();

                dailyContext.put(
                        "generated_for_date",
                        LocalDate.now(ZoneId.of("Asia/Seoul")).toString()
                );

                dailyContext.put(
                        "eligible_conditions",
                        eligibleConditions
                );

                dailyContext.put("records", records);

                // 4. Flow에 전달할 JSON 문자열 생성
                userContext = objectMapper.writeValueAsString(
                        dailyContext
                );
            }

        } catch (Exception e) {
            log.warn(
                    "Daily Question context creation failed; using legacy AI",
                    e
            );
        }
    }

    // 5. Flow 또는 기존 AI 호출
    DiaryAIPort.DailyQuestionResult result =
            diaryAIPort.generateDailyQuestionResult(
                    questionType,
                    userContext
            );

    return TodayQuestionResponse.of(
            result.questionType(),
            result.questionText()
    );
}

    @Override
    @Transactional
    public TailQuestionResponse createTailQuestion(UUID userId, UUID questionId) {
        DailyQuestion parentQuestion = findOwnedQuestion(userId, questionId);
        String questionText = diaryAIPort.generateTailQuestion(
                parentQuestion.getQuestionText(),
                parentQuestion.getUserAnswer()
        );
        TailQuestion tailQuestion = TailQuestion.builder()
                .parentQuestionId(questionId)
                .questionText(questionText)
                .build();
        return TailQuestionResponse.of(tailQuestionRepository.save(tailQuestion));
    }

    @Override
    @Transactional
    public TailQuestionResponse updateTailQuestionAnswer(
            UUID userId,
            UUID questionId,
            UUID tailId,
            UpdateTailAnswerRequest request
    ) {
        DailyQuestion parentQuestion = findOwnedQuestion(userId, questionId);
        DailyRecord record = findOwnedRecord(parentQuestion, userId);
        TailQuestion tailQuestion = tailQuestionRepository.findById(tailId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND));
        if (!tailQuestion.getParentQuestionId().equals(questionId)) {
            throw new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND);
        }
        tailQuestion = tailQuestionRepository.save(tailQuestion.withUserAnswer(request.userAnswer()));
        MetacognitionSummary metacognition = metacognitionAnalysisService.analyzeAndSave(
                userId,
                record.getRecordId(),
                MetacognitionSourceType.TAIL_QUESTION,
                tailId,
                request.userAnswer()
        );
        return TailQuestionResponse.of(tailQuestion, metacognition);
    }
    private List<Map<String, Object>> loadRecentRecords(UUID userId) {

    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    List<Map<String, Object>> records = new ArrayList<>();

    List<DailyRecord> recentRecords = dailyRecordRepository
            .findByUserIdOrderByCreatedAtDesc(
                    userId,
                    PageRequest.of(0, 30)
            )
            .getContent();

    for (DailyRecord record : recentRecords) {

        LocalDate recordDate = record.getRecordDate();

        // 최근 7일간의 과거 기록만 사용
        if (recordDate == null
                || !recordDate.isBefore(today)
                || recordDate.isBefore(today.minusDays(7))) {
            continue;
        }

        List<String> answers = new ArrayList<>();
        List<String> tags = new ArrayList<>();

        for (DailyQuestion question :
                dailyQuestionRepository.findByRecordId(record.getRecordId())) {

            String answer = question.getUserAnswer();

            if (answer != null && !answer.isBlank()) {
                answers.add(answer.trim());
            }
            if (question.getUserAnswerTags() != null) {
        for (String tag : question.getUserAnswerTags()) {
        if (tag != null && !tag.isBlank()) {
            tags.add(tag.trim());
        }
    }
}
        }

        if (answers.isEmpty() && tags.isEmpty()) {
            continue;
        }

        Map<String, Object> item = new LinkedHashMap<>();

        item.put("record_id", record.getRecordId().toString());
        item.put("days_ago",
                ChronoUnit.DAYS.between(recordDate, today));
        item.put("content", String.join("\n", answers));
        item.put("user_answer_tags", tags);
        records.add(item);
    }

    return records;
}
    private List<Map<String, Object>> buildEligibleConditions(
        List<Map<String, Object>> records
) {
    List<Map<String, Object>> conditions = new ArrayList<>();

    for (Map<String, Object> record : records) {

        String content = (String) record.get("content");

        if (content == null || content.isBlank()) {
            continue;
        }

        // 기록에 미완료 상황이 명시된 경우만 확인
        boolean unresolved = List.of(
                "시작하지 못",
                "끝내지 못",
                "완료하지 못",
                "아직 끝나지 않",
                "아직 마치지 못"
        ).stream().anyMatch(content::contains);

        if (!unresolved) {
            continue;
        }

        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("record_ids", List.of(record.get("record_id")));
        evidence.put("description", content);

        Map<String, Object> condition = new LinkedHashMap<>();
        condition.put("condition", "TIME_UNRESOLVED_RECENT");
        condition.put("priority", 80);
        condition.put("evidence", evidence);

        conditions.add(condition);

        // 같은 유형의 조건은 우선 하나만 생성
        break;
    }

    return conditions;
}

    private List<Map<String, Object>> buildGrowthConditions(
        List<Map<String, Object>> records
) {
    List<Map<String, Object>> triggerEvidence = new ArrayList<>();
    List<String> supportingRecordIds = new ArrayList<>();

    for (Map<String, Object> record : records) {

        String recordId = (String) record.get("record_id");

        if (recordId == null) {
            continue;
        }

        List<MetacogTrigger> triggers =
                metacogTriggerRepository.findByRecordId(
                        UUID.fromString(recordId)
                );

        for (MetacogTrigger trigger : triggers) {

            if (trigger.getTriggerId() == null) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("trigger_id", trigger.getTriggerId().toString());
            item.put("record_id", recordId);
            item.put("domain", String.valueOf(trigger.getDomain()));
            item.put("predicted_score", trigger.getPredictedScore());
            item.put("predicted_time_min", trigger.getPredictedTimeMin());
            item.put("predicted_satisfaction", trigger.getPredictedSatisfaction());

            if (trigger.hasActualResult()) {
                item.put("actual_score", trigger.getActualScore());
                item.put("actual_time_min", trigger.getActualTimeMin());
                item.put("actual_satisfaction", trigger.getActualSatisfaction());
            }

            triggerEvidence.add(item);

            if (!supportingRecordIds.contains(recordId)
                    && supportingRecordIds.size() < 2) {
                supportingRecordIds.add(recordId);
            }
        }
    }

    // 메타인지 트리거가 2개 미만이면 조건 생성 안 함
    if (triggerEvidence.size() < 2) {
        return List.of();
    }

    Map<String, Object> evidence = new LinkedHashMap<>();

    evidence.put("trigger_count", triggerEvidence.size());
    evidence.put("record_ids", supportingRecordIds);
    evidence.put("triggers", triggerEvidence);

    Map<String, Object> condition = new LinkedHashMap<>();

    condition.put("condition", "GROWTH_METACOG_TRIGGER_2PLUS");
    condition.put("priority", 90);
    condition.put("evidence", evidence);

    return List.of(condition);
}

private List<Map<String, Object>> buildDiscoveryKeywordConditions(
        List<Map<String, Object>> records
) {
    Map<String, List<String>> keywordRecords = new LinkedHashMap<>();

    for (Map<String, Object> record : records) {

        String recordId = (String) record.get("record_id");
        Object rawTags = record.get("user_answer_tags");

        if (recordId == null || !(rawTags instanceof List<?> tags)) {
            continue;
        }

        for (Object value : tags) {
            if (!(value instanceof String tag) || tag.isBlank()) {
                continue;
            }

            String keyword = tag.trim();

            List<String> recordIds = keywordRecords.computeIfAbsent(
                    keyword,
                    key -> new ArrayList<>()
            );

            // 같은 기록에서 중복된 태그는 1회만 인정
            if (!recordIds.contains(recordId)) {
                recordIds.add(recordId);
            }
        }
    }

    // 서로 다른 기록 3개 이상에서 등장한 키워드 찾기
    for (Map.Entry<String, List<String>> entry :
            keywordRecords.entrySet()) {

        if (entry.getValue().size() < 3) {
            continue;
        }

        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("keyword", entry.getKey());
        evidence.put("occurrence_count", entry.getValue().size());
        evidence.put("record_ids", entry.getValue());

        Map<String, Object> condition = new LinkedHashMap<>();
        condition.put("condition", "DISCOVERY_REPEATED_KEYWORD_3PLUS");
        condition.put("priority", 70);
        condition.put("evidence", evidence);

        return List.of(condition);
    }

    return List.of();
}

    private List<Map<String, Object>> buildRepeatedPredictionErrorConditions(
        List<Map<String, Object>> records
    ) {
    int scoreErrorCount = 0;
    int timeErrorCount = 0;
    int satisfactionErrorCount = 0;

    List<Map<String, Object>> triggerEvidence = new ArrayList<>();
    List<String> recordIds = new ArrayList<>();

    for (Map<String, Object> record : records) {
        String recordId = (String) record.get("record_id");

        if (recordId == null) {
            continue;
        }

        List<MetacogTrigger> triggers =
                metacogTriggerRepository.findByRecordId(
                        UUID.fromString(recordId)
                );

        for (MetacogTrigger trigger : triggers) {

            if (!trigger.hasActualResult()
                    || trigger.getTriggerId() == null) {
                continue;
            }

            double scoreError = Math.abs(
                    trigger.getPredictedScore() - trigger.getActualScore()
            );

            double timeError = Math.abs(
                    trigger.getPredictedTimeMin() - trigger.getActualTimeMin()
            );

            double satisfactionError = Math.abs(
                    trigger.getPredictedSatisfaction()
                            - trigger.getActualSatisfaction()
            );

            if (scoreError == 0
                    && timeError == 0
                    && satisfactionError == 0) {
                continue;
            }

            if (scoreError > 0) scoreErrorCount++;
            if (timeError > 0) timeErrorCount++;
            if (satisfactionError > 0) satisfactionErrorCount++;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("trigger_id", trigger.getTriggerId().toString());
            item.put("record_id", recordId);
            item.put("score_error", scoreError);
            item.put("time_error", timeError);
            item.put("satisfaction_error", satisfactionError);

            triggerEvidence.add(item);

            if (!recordIds.contains(recordId)
                    && recordIds.size() < 2) {
                recordIds.add(recordId);
            }
        }
    }

    // 동일 지표에서 오차가 2회 이상 발생했는지 확인
    if (scoreErrorCount < 2
            && timeErrorCount < 2
            && satisfactionErrorCount < 2) {
        return List.of();
    }

    Map<String, Object> evidence = new LinkedHashMap<>();
    evidence.put("record_ids", recordIds);
    evidence.put("score_error_count", scoreErrorCount);
    evidence.put("time_error_count", timeErrorCount);
    evidence.put("satisfaction_error_count", satisfactionErrorCount);
    evidence.put("triggers", triggerEvidence);

    Map<String, Object> condition = new LinkedHashMap<>();
    condition.put("condition", "GROWTH_REPEATED_PREDICTION_ERROR");
    condition.put("priority", 90);
    condition.put("evidence", evidence);

    return List.of(condition);
}
    private DailyQuestion findOwnedQuestion(UUID userId, UUID questionId) {
        DailyQuestion question = dailyQuestionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));
        findOwnedRecord(question, userId);
        return question;
    }

    private DailyRecord findOwnedRecord(DailyQuestion question, UUID userId) {
        DailyRecord record = dailyRecordRepository.findById(question.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return record;
    }
}
