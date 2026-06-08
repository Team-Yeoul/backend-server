package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;

import java.util.Optional;
import java.util.UUID;

public interface TailQuestionRepositoryPort {

    TailQuestionEntity save(TailQuestionEntity entity);

    Optional<TailQuestionEntity> findById(UUID tailId);

    Optional<TailQuestionEntity> findByTailIdAndParentQuestionId(UUID tailId, UUID parentQuestionId);
}
