package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class TailQuestionRepositoryAdapter implements TailQuestionRepositoryPort {

    private final JpaTailQuestionRepository jpaTailQuestionRepository;

    @Override
    public TailQuestion save(TailQuestion tailQuestion) {
        return jpaTailQuestionRepository.save(TailQuestionEntity.fromDomain(tailQuestion)).toDomain();
    }

    @Override
    public Optional<TailQuestion> findById(UUID tailId) {
        return jpaTailQuestionRepository.findById(tailId).map(TailQuestionEntity::toDomain);
    }
}
