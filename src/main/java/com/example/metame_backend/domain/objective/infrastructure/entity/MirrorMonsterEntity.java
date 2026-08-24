package com.example.metame_backend.domain.objective.infrastructure.entity;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "mirror_monsters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MirrorMonsterEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "monster_id", updatable = false, nullable = false)
    private UUID monsterId;

    @Column(name = "monster_code", unique = true, nullable = false)
    private String monsterCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stage_titles", columnDefinition = "jsonb")
    private Map<String, Object> stageTitles;

    @Column(name = "monster_description", nullable = false, columnDefinition = "TEXT")
    private String monsterDescription;

    @Column(name = "category", nullable = false)
    private String category;

    @Column(name = "awareness_level", nullable = false)
    private short awarenessLevel;

    @Column(name = "activeness", nullable = false)
    private short activeness;

    @Column(name = "universality", nullable = false)
    private short universality;

    @Column(name = "maturity", nullable = false)
    private short maturity;

    @Column(name = "base_rarity_score", nullable = false)
    private short baseRarityScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "base_rarity", nullable = false)
    private MonsterRarity baseRarity;

    @Column(name = "condition_type", nullable = false)
    private String conditionType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "condition_value", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> conditionValue;

    @Column(name = "icon_url")
    private String iconUrl;

    public MirrorMonster toDomain() {
        return MirrorMonster.builder()
                .monsterId(monsterId)
                .monsterCode(MonsterCode.valueOf(monsterCode))
                .stageTitles(stageTitles)
                .monsterDescription(monsterDescription)
                .category(MonsterCategory.valueOf(category))
                .awarenessLevel(awarenessLevel)
                .activeness(activeness)
                .universality(universality)
                .maturity(maturity)
                .baseRarityScore(baseRarityScore)
                .baseRarity(baseRarity)
                .conditionType(ConditionType.valueOf(conditionType))
                .conditionValue(conditionValue)
                .iconUrl(iconUrl)
                .build();
    }

    public static MirrorMonsterEntity fromDomain(MirrorMonster monster) {
        return MirrorMonsterEntity.builder()
                .monsterId(monster.getMonsterId())
                .monsterCode(monster.getMonsterCode().name())
                .stageTitles(monster.getStageTitles())
                .monsterDescription(monster.getMonsterDescription())
                .category(monster.getCategory().name())
                .awarenessLevel(monster.getAwarenessLevel())
                .activeness(monster.getActiveness())
                .universality(monster.getUniversality())
                .maturity(monster.getMaturity())
                .baseRarityScore(monster.getBaseRarityScore())
                .baseRarity(monster.getBaseRarity())
                .conditionType(monster.getConditionType().name())
                .conditionValue(monster.getConditionValue())
                .iconUrl(monster.getIconUrl())
                .build();
    }
}
