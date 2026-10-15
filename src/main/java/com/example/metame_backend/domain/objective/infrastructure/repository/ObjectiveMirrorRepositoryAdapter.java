package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveMirrorRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.infrastructure.entity.ObjectiveMirrorEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ObjectiveMirrorRepositoryAdapter implements ObjectiveMirrorRepositoryPort {

    private final ObjectiveMirrorJpaRepository objectiveMirrorJpaRepository;

    @Override
    public ObjectiveMirror save(ObjectiveMirror mirror) {
        return objectiveMirrorJpaRepository.save(ObjectiveMirrorEntity.fromDomain(mirror)).toDomain();
    }

    @Override
    public Optional<ObjectiveMirror> findById(UUID mirrorId) {
        return objectiveMirrorJpaRepository.findById(mirrorId).map(ObjectiveMirrorEntity::toDomain);
    }

    @Override
    public Page<ObjectiveMirror> findAllByUserId(UUID userId, Pageable pageable) {
        return objectiveMirrorJpaRepository.findByUserId(userId, pageable).map(ObjectiveMirrorEntity::toDomain);
    }
}
