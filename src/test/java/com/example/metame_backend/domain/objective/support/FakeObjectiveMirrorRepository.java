package com.example.metame_backend.domain.objective.support;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveMirrorRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeObjectiveMirrorRepository implements ObjectiveMirrorRepositoryPort {

    private final Map<UUID, ObjectiveMirror> store = new LinkedHashMap<>();

    @Override
    public ObjectiveMirror save(ObjectiveMirror mirror) {
        UUID id = mirror.getMirrorId() != null ? mirror.getMirrorId() : UUID.randomUUID();
        ObjectiveMirror saved = ObjectiveMirror.builder()
                .mirrorId(id)
                .userId(mirror.getUserId())
                .recordId(mirror.getRecordId())
                .originalEmotion(mirror.getOriginalEmotion())
                .objectiveFact(mirror.getObjectiveFact())
                .createdAt(mirror.getCreatedAt() != null ? mirror.getCreatedAt() : LocalDateTime.now())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<ObjectiveMirror> findById(UUID mirrorId) {
        return Optional.ofNullable(store.get(mirrorId));
    }
}
