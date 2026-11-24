package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CogniSelector 단위 테스트")
class CogniSelectorTest {

    private static final List<MirrorMonster> CATALOG = List.of(
            monster(MonsterCode.EXTERNAL_BLAME),
            monster(MonsterCode.SELF_BLAME),
            monster(MonsterCode.PROCRASTINATION));

    @Test
    @DisplayName("가장 많이 드러난 패턴의 몬스터를 고른다")
    void picksHighestCount() {
        MirrorMonster selected = CogniSelector.select(
                Map.of("SELF_BLAME", 3, "PROCRASTINATION", 1), CATALOG, new Random(1));

        assertThat(selected.getMonsterCode()).isEqualTo(MonsterCode.SELF_BLAME);
    }

    @Test
    @DisplayName("동점이면 동점 후보 중에서만 무작위로 고른다")
    void tieIsBrokenRandomlyAmongTiedCandidates() {
        Map<String, Integer> tie = Map.of("EXTERNAL_BLAME", 2, "PROCRASTINATION", 2);
        Random random = new Random(42);
        Set<MonsterCode> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            seen.add(CogniSelector.select(tie, CATALOG, random).getMonsterCode());
        }

        assertThat(seen).containsExactlyInAnyOrder(MonsterCode.EXTERNAL_BLAME, MonsterCode.PROCRASTINATION);
    }

    @Test
    @DisplayName("드러난 패턴이 없으면 COMMON 등급 몬스터 중에서만 무작위로 고른다")
    void noDetectedPattern_picksFromCommonOnly() {
        List<MirrorMonster> catalog = List.of(
                monster(MonsterCode.EXTERNAL_BLAME, MonsterRarity.RARE),
                monster(MonsterCode.SELF_BLAME, MonsterRarity.COMMON),
                monster(MonsterCode.PROCRASTINATION, MonsterRarity.EPIC));

        Random random = new Random(7);
        for (int i = 0; i < 20; i++) {
            assertThat(CogniSelector.select(Map.of(), catalog, random).getMonsterCode())
                    .isEqualTo(MonsterCode.SELF_BLAME);
        }
    }

    @Test
    @DisplayName("COMMON 몬스터가 없으면 카탈로그 전체에서 무작위로 고른다")
    void noCommonMonster_picksFromCatalog() {
        List<MirrorMonster> catalog = List.of(monster(MonsterCode.EXTERNAL_BLAME, MonsterRarity.RARE));

        assertThat(CogniSelector.select(Map.of(), catalog, new Random(7)).getMonsterCode())
                .isEqualTo(MonsterCode.EXTERNAL_BLAME);
    }

    @Test
    @DisplayName("카탈로그에 없는 코드의 횟수는 무시한다")
    void countsOutsideCatalogAreIgnored() {
        MirrorMonster selected = CogniSelector.select(
                Map.of("SLIME", 9, "SELF_BLAME", 1), CATALOG, new Random(3));

        assertThat(selected.getMonsterCode()).isEqualTo(MonsterCode.SELF_BLAME);
    }

    @Test
    @DisplayName("카탈로그가 비어 있으면 MIRROR_MONSTER_NOT_FOUND 예외가 발생한다")
    void emptyCatalog_throwsException() {
        assertThatThrownBy(() -> CogniSelector.select(Map.of(), List.of(), new Random(1)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.MIRROR_MONSTER_NOT_FOUND));
    }

    @Test
    @DisplayName("첫 코그니 후보는 아이콘 이미지가 있는 몬스터만 남긴다")
    void withIcon_keepsOnlyMonstersWithIcon() {
        List<MirrorMonster> catalog = List.of(
                withIconUrl(MonsterCode.EXTERNAL_BLAME, "monsters/png/EXTERNAL_BLAME/0.png"),
                withIconUrl(MonsterCode.SELF_BLAME, null),
                withIconUrl(MonsterCode.PROCRASTINATION, " "));

        assertThat(CogniSelector.withIcon(catalog))
                .extracting(MirrorMonster::getMonsterCode)
                .containsExactly(MonsterCode.EXTERNAL_BLAME);
    }

    @Test
    @DisplayName("아이콘이 있는 몬스터가 하나도 없으면 카탈로그를 그대로 쓴다")
    void withIcon_noneHasIcon_keepsCatalog() {
        assertThat(CogniSelector.withIcon(CATALOG)).isEqualTo(CATALOG);
    }

    private static MirrorMonster withIconUrl(MonsterCode code, String iconUrl) {
        return monster(code).toBuilder().iconUrl(iconUrl).build();
    }

    private static MirrorMonster monster(MonsterCode code) {
        return monster(code, MonsterRarity.COMMON);
    }

    private static MirrorMonster monster(MonsterCode code, MonsterRarity rarity) {
        return MirrorMonster.builder()
                .monsterCode(code)
                .monsterDescription("설명")
                .category(MonsterCategory.COGNITIVE)
                .baseRarity(rarity)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of(code.name()), "min_count", 1))
                .build();
    }
}
