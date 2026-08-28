package com.example.metame_backend.domain.objective.domain;

/**
 * sources/Metame_기능명세서 "객관화 결과" 문서의 칭호 단계/등급 산정 규칙.
 * - 칭호 단계: 누적 개수 0~9=1단계, 10~99=2단계, 100~999=3단계, 1000~=4단계
 * - 등급 점수: mirror_monsters.base_rarity_score(4항목 합산, 0~8) + 단계 보너스(0~3) → 등급표로 환산
 */
public final class MonsterProgressionPolicy {

    private MonsterProgressionPolicy() {
    }

    public static short titleStageOf(long monsterCount) {
        if (monsterCount >= 1000) {
            return 4;
        }
        if (monsterCount >= 100) {
            return 3;
        }
        if (monsterCount >= 10) {
            return 2;
        }
        return 1;
    }

    private static int stageBonusOf(short titleStage) {
        return switch (titleStage) {
            case 4 -> 3;
            case 3 -> 2;
            case 2 -> 1;
            default -> 0;
        };
    }

    public static MonsterRarity effectiveRarityOf(int baseRarityScore, short titleStage) {
        int score = Math.min(11, baseRarityScore + stageBonusOf(titleStage));
        if (score >= 11) {
            return MonsterRarity.DIVINE;
        }
        if (score >= 10) {
            return MonsterRarity.MYTHICAL;
        }
        if (score >= 8) {
            return MonsterRarity.LEGENDARY;
        }
        if (score >= 6) {
            return MonsterRarity.EPIC;
        }
        if (score >= 4) {
            return MonsterRarity.RARE;
        }
        if (score >= 2) {
            return MonsterRarity.UNCOMMON;
        }
        return MonsterRarity.COMMON;
    }
}
