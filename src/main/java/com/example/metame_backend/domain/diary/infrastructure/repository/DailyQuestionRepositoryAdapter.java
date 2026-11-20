package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class DailyQuestionRepositoryAdapter implements DailyQuestionRepositoryPort {

    private final JpaDailyQuestionRepository jpaDailyQuestionRepository;

    @Override
    public DailyQuestion save(DailyQuestion question) {
        return jpaDailyQuestionRepository.save(DailyQuestionEntity.fromDomain(question)).toDomain();
    }

    @Override
    public Optional<DailyQuestion> findById(UUID questionId) {
        return jpaDailyQuestionRepository.findById(questionId).map(DailyQuestionEntity::toDomain);
    }

    @Override
    public Optional<DailyQuestion> findByIdForUpdate(UUID questionId) {
        return jpaDailyQuestionRepository.findForUpdate(questionId).map(DailyQuestionEntity::toDomain);
    }

    @Override
    public List<DailyQuestion> findByRecordId(UUID recordId) {
        return jpaDailyQuestionRepository.findByRecordId(recordId).stream()
                .map(DailyQuestionEntity::toDomain)
                .toList();
    }
}
