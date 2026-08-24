package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.TailQuestion;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeTailQuestionRepository implements TailQuestionRepositoryPort {

    private final Map<UUID, TailQuestion> store = new LinkedHashMap<>();

    @Override
    public TailQuestion save(TailQuestion tailQuestion) {
        UUID id = tailQuestion.getTailId() != null ? tailQuestion.getTailId() : UUID.randomUUID();
        TailQuestion saved = TailQuestion.builder()
                .tailId(id)
                .parentQuestionId(tailQuestion.getParentQuestionId())
                .questionText(tailQuestion.getQuestionText())
                .userAnswer(tailQuestion.getUserAnswer())
                .createdAt(tailQuestion.getCreatedAt() != null ? tailQuestion.getCreatedAt() : LocalDateTime.now())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<TailQuestion> findById(UUID tailId) {
        return Optional.ofNullable(store.get(tailId));
    }
}
