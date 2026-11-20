package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.DailyQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyQuestionRepositoryPort {

    DailyQuestion save(DailyQuestion question);

    Optional<DailyQuestion> findById(UUID questionId);

    /** 행 잠금을 잡고 DB의 최신 상태를 읽는다. 트랜잭션 안에서 호출해야 잠금이 유지된다. */
    Optional<DailyQuestion> findByIdForUpdate(UUID questionId);

    List<DailyQuestion> findByRecordId(UUID recordId);
}
