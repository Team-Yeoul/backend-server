package com.example.metame_backend.domain.objective.support;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveMirrorRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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

    @Override
    public Page<ObjectiveMirror> findAllByUserId(UUID userId, Pageable pageable) {
        List<ObjectiveMirror> all = store.values().stream()
                .filter(mirror -> mirror.getUserId().equals(userId))
                .sorted(Comparator.comparing(ObjectiveMirror::getCreatedAt).reversed())
                .toList();
        int from = Math.min((int) pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(new ArrayList<>(all.subList(from, to)), pageable, all.size());
    }
}
