package com.example.metame_backend.domain.objective.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "user_mirror_monsters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserMirrorMonsterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "monster_log_id", updatable = false, nullable = false)
    private UUID monsterLogId;

    @Column(name = "mirror_id", nullable = false)
    private UUID mirrorId;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;
}
