package com.example.metame_backend.domain.objective.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "user_monsters", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_monsters_user_monster", columnNames = {"user_id", "monster_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserMirrorMonsterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "user_monster_id", updatable = false, nullable = false)
    private UUID userMonsterId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;

    @Column(name = "monster_count", nullable = false)
    @Builder.Default
    private long monsterCount = 0L;

    @Column(name = "title_stage", nullable = false)
    @Builder.Default
    private short titleStage = 1;

    @Column(name = "effective_rarity")
    private String effectiveRarity;
}
