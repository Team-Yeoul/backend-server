package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;

import java.util.List;
import java.util.UUID;

public interface MirrorMonsterDetectionRepositoryPort {

    MirrorMonsterDetection save(MirrorMonsterDetection detection);

    List<MirrorMonsterDetection> findByMirrorId(UUID mirrorId);
}
