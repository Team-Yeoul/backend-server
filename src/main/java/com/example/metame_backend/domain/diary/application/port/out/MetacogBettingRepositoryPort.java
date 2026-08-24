package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;

import java.util.Optional;
import java.util.UUID;

public interface MetacogBettingRepositoryPort {

    MetacogBetting save(MetacogBetting betting);

    Optional<MetacogBetting> findById(UUID bettingId);

    boolean existsByTriggerId(UUID triggerId);
}
