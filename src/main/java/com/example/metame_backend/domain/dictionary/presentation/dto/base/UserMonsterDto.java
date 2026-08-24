package com.example.metame_backend.domain.dictionary.presentation.dto.base;

import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDto;

import java.util.UUID;

public record UserMonsterDto(
        UUID userMonsterId,
        UUID monsterId,
        long monsterCount,
        short titleStage,
        String effectiveRarity,
        MirrorMonsterDto monster
) {
    public static UserMonsterDto of(UserMonster userMonster, MirrorMonster monster) {
        return new UserMonsterDto(
                userMonster.getUserMonsterId(),
                userMonster.getMonsterId(),
                userMonster.getMonsterCount(),
                userMonster.getTitleStage(),
                userMonster.getEffectiveRarity(),
                MirrorMonsterDto.from(monster)
        );
    }
}
