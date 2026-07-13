package com.example.metame_backend.domain.objective.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "mirror_monster_detections")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MirrorMonsterDetectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "monster_detection_id", updatable = false, nullable = false)
    private UUID monsterDetectionId;

    @Column(name = "mirror_id", nullable = false)
    private UUID mirrorId;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;

    @Column(name = "detected_monster_count", nullable = false)
    private long detectedMonsterCount;
}
