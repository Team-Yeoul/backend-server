package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.TailQuestion;

import java.util.Optional;
import java.util.UUID;

public interface TailQuestionRepositoryPort {

    TailQuestion save(TailQuestion tailQuestion);

    Optional<TailQuestion> findById(UUID tailId);
}
