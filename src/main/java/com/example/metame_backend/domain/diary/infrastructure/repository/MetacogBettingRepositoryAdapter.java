package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.MetacogBettingRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MetacogBettingRepositoryAdapter implements MetacogBettingRepositoryPort {

    private final JpaMetacogBettingRepository jpaMetacogBettingRepository;

    @Override
    public MetacogBetting save(MetacogBetting betting) {
        return jpaMetacogBettingRepository.save(MetacogBettingEntity.fromDomain(betting)).toDomain();
    }

    @Override
    public Optional<MetacogBetting> findById(UUID bettingId) {
        return jpaMetacogBettingRepository.findById(bettingId).map(MetacogBettingEntity::toDomain);
    }

    @Override
    public Optional<MetacogBetting> findByIdForUpdate(UUID bettingId) {
        return jpaMetacogBettingRepository.findByBettingId(bettingId).map(MetacogBettingEntity::toDomain);
    }

    @Override
    public boolean existsByTriggerId(UUID triggerId) {
        return jpaMetacogBettingRepository.existsByTriggerId(triggerId);
    }
}
