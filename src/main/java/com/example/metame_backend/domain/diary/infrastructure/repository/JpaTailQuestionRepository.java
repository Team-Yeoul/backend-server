package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JpaTailQuestionRepository extends JpaRepository<TailQuestionEntity, UUID>, TailQuestionRepositoryPort {

    @Override
    Optional<TailQuestionEntity> findByTailIdAndParentQuestionId(UUID tailId, UUID parentQuestionId);
}
