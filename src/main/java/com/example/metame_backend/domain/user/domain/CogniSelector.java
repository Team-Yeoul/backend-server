package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 온보딩 첫 코그니 선택 규칙.
 * <p>
 * 카탈로그 몬스터 중 분석에서 가장 많이 드러난 패턴을 고르고, 동점이면 무작위로 하나를 고른다.
 * 드러난 패턴이 하나도 없으면(AI 실패 포함) COMMON 등급 몬스터 중에서 무작위로 고른다.
 * COMMON 몬스터가 없으면 카탈로그 전체에서 고른다.
 */
public final class CogniSelector {

    private CogniSelector() {
    }

    public static MirrorMonster select(Map<String, Integer> tagCounts, List<MirrorMonster> catalog, Random random) {
        if (catalog.isEmpty()) {
            throw new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND);
        }
        int max = catalog.stream()
                .mapToInt(monster -> tagCounts.getOrDefault(monster.getMonsterCode().name(), 0))
                .max()
                .orElse(0);
        List<MirrorMonster> candidates = max == 0
                ? commonOrAll(catalog)
                : catalog.stream()
                .filter(monster -> tagCounts.getOrDefault(monster.getMonsterCode().name(), 0) == max)
                .toList();
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * 첫 코그니 후보: 아이콘 이미지가 있는 몬스터만 남긴다.
     * 아이콘이 없는 몬스터(아직 그림이 없는 종)를 배정하면 앱이 기본 그림을 보여 줘 이름과 그림이 맞지 않는다.
     * 아이콘이 있는 몬스터가 하나도 없어도 아이콘 없는 몬스터로 대신하지 않는다(빈 목록이면 {@link #select}가 MIRROR_MONSTER_NOT_FOUND).
     */
    public static List<MirrorMonster> withIcon(List<MirrorMonster> catalog) {
        return catalog.stream()
                .filter(CogniSelector::hasIcon)
                .toList();
    }

    /** 아이콘 이미지가 있는 몬스터인지. */
    public static boolean hasIcon(MirrorMonster monster) {
        return monster.getIconUrl() != null && !monster.getIconUrl().isBlank();
    }

    private static List<MirrorMonster> commonOrAll(List<MirrorMonster> catalog) {
        List<MirrorMonster> common = catalog.stream()
                .filter(monster -> monster.getBaseRarity() == MonsterRarity.COMMON)
                .toList();
        return common.isEmpty() ? catalog : common;
    }
}
