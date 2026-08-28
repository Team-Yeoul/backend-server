package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.DailyQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyQuestionRepositoryPort {

    DailyQuestion save(DailyQuestion question);

    Optional<DailyQuestion> findById(UUID questionId);

    List<DailyQuestion> findByRecordId(UUID recordId);
}
