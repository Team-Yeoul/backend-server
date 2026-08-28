package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterDetectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MirrorMonsterDetectionJpaRepository extends JpaRepository<MirrorMonsterDetectionEntity, UUID> {

    List<MirrorMonsterDetectionEntity> findByMirrorId(UUID mirrorId);
}
