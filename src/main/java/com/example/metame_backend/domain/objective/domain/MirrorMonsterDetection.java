package com.example.metame_backend.domain.objective.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class MirrorMonsterDetection {

    private final UUID monsterDetectionId;
    private final UUID mirrorId;
    private final UUID monsterId;
    private final long detectedMonsterCount;
}
