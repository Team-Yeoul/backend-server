package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.ObjectiveMirrorEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ObjectiveMirrorJpaRepository extends JpaRepository<ObjectiveMirrorEntity, UUID> {

    Page<ObjectiveMirrorEntity> findByUserId(UUID userId, Pageable pageable);
}
