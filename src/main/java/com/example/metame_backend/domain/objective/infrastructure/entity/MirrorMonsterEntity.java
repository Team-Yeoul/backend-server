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

    @Column(name = "monster_name", nullable = false)
    private String monsterName;

    @Column(name = "monster_description", nullable = false, columnDefinition = "TEXT")
    private String monsterDescription;

    @Column(name = "condition_type", nullable = false)
    private String conditionType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "condition_value", nullable = false, columnDefinition = "jsonb")
    private String conditionValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "rarity", nullable = false)
    private MonsterRarity rarity;

    @Column(name = "icon_url")
    private String iconUrl;
}
