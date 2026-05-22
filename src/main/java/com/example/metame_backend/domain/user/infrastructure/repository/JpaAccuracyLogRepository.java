package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA 기반 정확도 로그 저장소.
 */
public interface JpaAccuracyLogRepository extends JpaRepository<AccuracyLogEntity, UUID>, AccuracyLogRepositoryPort {

    @Override
    Optional<AccuracyLogEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    @Override
    List<AccuracyLogEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @Override
    @Modifying
    @Query("DELETE FROM AccuracyLogEntity a WHERE a.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
