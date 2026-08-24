package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.AccuracyLog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccuracyLogRepositoryPort {

    Optional<AccuracyLog> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    List<AccuracyLog> findByUserIdOrderByCreatedAtDesc(UUID userId);

    AccuracyLog save(AccuracyLog accuracyLog);

    void deleteByUserId(UUID userId);
}
