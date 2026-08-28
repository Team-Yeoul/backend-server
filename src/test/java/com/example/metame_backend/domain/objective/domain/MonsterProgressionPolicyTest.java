package com.example.metame_backend.domain.objective.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MonsterProgressionPolicy 단위 테스트")
class MonsterProgressionPolicyTest {

    @ParameterizedTest(name = "누적 개수 {0}개면 칭호 단계는 {1}단계")
    @CsvSource({
            "0, 1",
            "9, 1",
            "10, 2",
            "99, 2",
            "100, 3",
            "999, 3",
            "1000, 4",
            "10000, 4"
    })
    @DisplayName("칭호 단계는 누적 개수 구간(0-9/10-99/100-999/1000~)에 따라 산정된다")
    void titleStageOf(long monsterCount, short expectedStage) {
        assertThat(MonsterProgressionPolicy.titleStageOf(monsterCount)).isEqualTo(expectedStage);
    }

    @ParameterizedTest(name = "기본 점수 {0} + 1단계(보너스 0) = {1}")
    @CsvSource({
            "0, COMMON",
            "1, COMMON",
            "2, UNCOMMON",
            "3, UNCOMMON",
            "4, RARE",
            "5, RARE",
            "6, EPIC",
            "7, EPIC",
            "8, LEGENDARY"
    })
    @DisplayName("1단계(보너스 0점)에서는 기본 점수 그대로 등급표에 대입된다")
    void effectiveRarityOf_stage1(int baseScore, MonsterRarity expected) {
        assertThat(MonsterProgressionPolicy.effectiveRarityOf(baseScore, (short) 1)).isEqualTo(expected);
    }

    @Test
    @DisplayName("칭호 단계가 올라가면 보너스 점수만큼 등급이 상승한다")
    void effectiveRarityOf_stageBonusUpgradesRarity() {
        // 기본 점수 8(LEGENDARY) + 4단계 보너스 3점 = 11점 → DIVINE
        assertThat(MonsterProgressionPolicy.effectiveRarityOf(8, (short) 4)).isEqualTo(MonsterRarity.DIVINE);
        // 기본 점수 8 + 3단계 보너스 2점 = 10점 → MYTHICAL
        assertThat(MonsterProgressionPolicy.effectiveRarityOf(8, (short) 3)).isEqualTo(MonsterRarity.MYTHICAL);
    }

    @Test
    @DisplayName("점수는 11점을 초과해도 DIVINE으로 상한이 걸린다")
    void effectiveRarityOf_capsAtDivine() {
        assertThat(MonsterProgressionPolicy.effectiveRarityOf(8, (short) 4)).isEqualTo(MonsterRarity.DIVINE);
    }
}
