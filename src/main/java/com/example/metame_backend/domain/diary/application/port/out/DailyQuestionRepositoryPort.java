package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyQuestionRepositoryPort {

    DailyQuestionEntity save(DailyQuestionEntity entity);

    Optional<DailyQuestionEntity> findById(UUID questionId);

    List<DailyQuestionEntity> findByRecordId(UUID recordId);

    List<DailyQuestionEntity> findByRecordIdIn(List<UUID> recordIds);
}
