package com.example.metame_backend.domain.objective.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class MirrorMonster {

    private final UUID monsterId;
    private final MonsterCode monsterCode;
    private final Map<String, Object> stageTitles;
    private final String monsterDescription;
    private final MonsterCategory category;
    private final short awarenessLevel;
    private final short activeness;
    private final short universality;
    private final short maturity;
    private final short baseRarityScore;
    private final MonsterRarity baseRarity;
    private final ConditionType conditionType;
    private final Map<String, Object> conditionValue;
    private final String iconUrl;

    /**
     * DB(jsonb)에는 아직 이 앱의 {@link MonsterCode}에 없는 코드(STEP2용 등)가 들어있을 수 있으므로
     * 알 수 없는 값은 조용히 걸러낸다.
     */
    /** 아이콘 이미지가 있는 몬스터인지. 아이콘 없는 몬스터는 배정·포획·도감에서 모두 뺀다. */
    public boolean hasIcon() {
        return iconUrl != null && !iconUrl.isBlank();
    }

    public List<MonsterCode> getConditionTags() {
        Object tags = conditionValue == null ? null : conditionValue.get("tags");
        if (!(tags instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(String::valueOf)
                .map(MirrorMonster::parseCode)
                .flatMap(Optional::stream)
                .toList();
    }

    public int getMinCount() {
        Object minCount = conditionValue == null ? null : conditionValue.get("min_count");
        if (minCount instanceof Number number) {
            return number.intValue();
        }
        return 1;
    }

    private static Optional<MonsterCode> parseCode(String code) {
        try {
            return Optional.of(MonsterCode.valueOf(code));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
