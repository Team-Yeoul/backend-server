package com.example.metame_backend.domain.objective.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

@Getter
@Builder
public class UserMonster {

    private final UUID userMonsterId;
    private final UUID userId;
    private final UUID monsterId;
    private final long monsterCount;
    private final short titleStage;
    private final String effectiveRarity;

    /**
     * 신규 캡처(없으면 1개, 있으면 +1) 후의 상태를 계산한다. 칭호 단계와 실효 희귀도는
     * 매번 누적 개수 기준으로 다시 산정한다({@link MonsterProgressionPolicy} 참고).
     */
    public static UserMonster capture(UUID existingUserMonsterId, UUID userId, UUID monsterId,
                                       long previousCount, MirrorMonster monster) {
        long newCount = previousCount + 1;
        short titleStage = MonsterProgressionPolicy.titleStageOf(newCount);
        MonsterRarity effectiveRarity = MonsterProgressionPolicy.effectiveRarityOf(monster.getBaseRarityScore(), titleStage);
        return UserMonster.builder()
                .userMonsterId(existingUserMonsterId)
                .userId(userId)
                .monsterId(monsterId)
                .monsterCount(newCount)
                .titleStage(titleStage)
                .effectiveRarity(effectiveRarity.name())
                .build();
    }
}
