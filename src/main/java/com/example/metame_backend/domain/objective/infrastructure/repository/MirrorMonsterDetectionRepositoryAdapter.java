package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterDetectionRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;
import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterDetectionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MirrorMonsterDetectionRepositoryAdapter implements MirrorMonsterDetectionRepositoryPort {

    private final MirrorMonsterDetectionJpaRepository mirrorMonsterDetectionJpaRepository;

    @Override
    public MirrorMonsterDetection save(MirrorMonsterDetection detection) {
        return mirrorMonsterDetectionJpaRepository.save(MirrorMonsterDetectionEntity.fromDomain(detection)).toDomain();
    }

    @Override
    public List<MirrorMonsterDetection> findByMirrorId(UUID mirrorId) {
        return mirrorMonsterDetectionJpaRepository.findByMirrorId(mirrorId).stream()
                .map(MirrorMonsterDetectionEntity::toDomain)
                .toList();
    }
}
