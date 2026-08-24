package com.example.metame_backend.domain.objective.support;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterDetectionRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FakeMirrorMonsterDetectionRepository implements MirrorMonsterDetectionRepositoryPort {

    private final Map<UUID, MirrorMonsterDetection> store = new LinkedHashMap<>();

    @Override
    public MirrorMonsterDetection save(MirrorMonsterDetection detection) {
        UUID id = detection.getMonsterDetectionId() != null ? detection.getMonsterDetectionId() : UUID.randomUUID();
        MirrorMonsterDetection saved = MirrorMonsterDetection.builder()
                .monsterDetectionId(id)
                .mirrorId(detection.getMirrorId())
                .monsterId(detection.getMonsterId())
                .detectedMonsterCount(detection.getDetectedMonsterCount())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public List<MirrorMonsterDetection> findByMirrorId(UUID mirrorId) {
        return store.values().stream()
                .filter(detection -> detection.getMirrorId().equals(mirrorId))
                .toList();
    }
}
