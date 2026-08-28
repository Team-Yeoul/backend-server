package com.example.metame_backend.domain.objective.presentation.dto.base;

import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;

import java.util.UUID;

public record MirrorMonsterDetectionDto(
        UUID monsterDetectionId,
        UUID mirrorId,
        UUID monsterId,
        long detectedMonsterCount,
        MirrorMonsterDto monster
) {
    public static MirrorMonsterDetectionDto of(MirrorMonsterDetection detection, MirrorMonster monster) {
        return new MirrorMonsterDetectionDto(
                detection.getMonsterDetectionId(),
                detection.getMirrorId(),
                detection.getMonsterId(),
                detection.getDetectedMonsterCount(),
                MirrorMonsterDto.from(monster)
        );
    }
}
