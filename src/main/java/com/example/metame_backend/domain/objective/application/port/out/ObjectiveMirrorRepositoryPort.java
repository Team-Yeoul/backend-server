package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;

import java.util.Optional;
import java.util.UUID;

public interface ObjectiveMirrorRepositoryPort {

    ObjectiveMirror save(ObjectiveMirror mirror);

    Optional<ObjectiveMirror> findById(UUID mirrorId);
}
