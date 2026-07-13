package com.example.metame_backend.domain.objective.infrastructure.entity;

import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "mirror_monsters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MirrorMonsterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "monster_id", updatable = false, nullable = false)
    private UUID monsterId;

    @Column(name = "monster_code", unique = true, nullable = false)
    private String monsterCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stage_titles", columnDefinition = "jsonb")
    private String stageTitles;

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
    private String conditionValue;

    @Column(name = "icon_url")
    private String iconUrl;
}
