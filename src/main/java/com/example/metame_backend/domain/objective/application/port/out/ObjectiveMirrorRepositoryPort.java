package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface ObjectiveMirrorRepositoryPort {

    ObjectiveMirror save(ObjectiveMirror mirror);

    Optional<ObjectiveMirror> findById(UUID mirrorId);

    Page<ObjectiveMirror> findAllByUserId(UUID userId, Pageable pageable);
}
