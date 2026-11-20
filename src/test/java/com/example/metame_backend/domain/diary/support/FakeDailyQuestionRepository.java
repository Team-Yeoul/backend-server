package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class FakeDailyQuestionRepository implements DailyQuestionRepositoryPort {

    private final Map<UUID, DailyQuestion> store = new LinkedHashMap<>();

    @Override
    public DailyQuestion save(DailyQuestion question) {
        UUID id = question.getQuestionId() != null ? question.getQuestionId() : UUID.randomUUID();
        DailyQuestion saved = DailyQuestion.builder()
                .questionId(id)
                .recordId(question.getRecordId())
                .questionType(question.getQuestionType())
                .questionText(question.getQuestionText())
                .answerType(question.getAnswerType())
                .userAnswer(question.getUserAnswer())
                .userAnswerTags(question.getUserAnswerTags())
                .emotionTag(question.getEmotionTag())
                .sceneDescription(question.getSceneDescription())
                .isMyselfMoment(question.isMyselfMoment())
                .myselfMomentDesc(question.getMyselfMomentDesc())
                .depthScore(question.getDepthScore())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<DailyQuestion> findById(UUID questionId) {
        return Optional.ofNullable(store.get(questionId));
    }

    @Override
    public Optional<DailyQuestion> findByIdForUpdate(UUID questionId) {
        return findById(questionId);
    }

    @Override
    public List<DailyQuestion> findByRecordId(UUID recordId) {
        return store.values().stream()
                .filter(question -> question.getRecordId().equals(recordId))
                .collect(Collectors.toList());
    }
}
