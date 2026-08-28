package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AccuracyLogRepositoryAdapter implements AccuracyLogRepositoryPort {

    private final JpaAccuracyLogRepository jpaAccuracyLogRepository;

    @Override
    public Optional<AccuracyLog> findTopByUserIdOrderByCreatedAtDesc(UUID userId) {
        return jpaAccuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(userId).map(AccuracyLogEntity::toDomain);
    }

    @Override
    public List<AccuracyLog> findByUserIdOrderByCreatedAtDesc(UUID userId) {
        return jpaAccuracyLogRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(AccuracyLogEntity::toDomain)
                .toList();
    }

    @Override
    public AccuracyLog save(AccuracyLog accuracyLog) {
        return jpaAccuracyLogRepository.save(AccuracyLogEntity.fromDomain(accuracyLog)).toDomain();
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jpaAccuracyLogRepository.deleteByUserId(userId);
    }
}
