package com.example.metame_backend.domain.objective.presentation.dto.base;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;

import java.util.Map;
import java.util.UUID;

public record MirrorMonsterDto(
        UUID monsterId,
        MonsterCode monsterCode,
        short awarenessLevel,
        short activeness,
        short universality,
        short maturity,
        short baseRarityScore,
        String monsterDescription,
        MonsterCategory category,
        ConditionType conditionType,
        Map<String, Object> conditionValue,
        MonsterRarity baseRarity,
        String iconUrl
) {
    public static MirrorMonsterDto from(MirrorMonster monster) {
        return new MirrorMonsterDto(
                monster.getMonsterId(),
                monster.getMonsterCode(),
                monster.getAwarenessLevel(),
                monster.getActiveness(),
                monster.getUniversality(),
                monster.getMaturity(),
                monster.getBaseRarityScore(),
                monster.getMonsterDescription(),
                monster.getCategory(),
                monster.getConditionType(),
                monster.getConditionValue(),
                monster.getBaseRarity(),
                monster.getIconUrl()
        );
    }
}
