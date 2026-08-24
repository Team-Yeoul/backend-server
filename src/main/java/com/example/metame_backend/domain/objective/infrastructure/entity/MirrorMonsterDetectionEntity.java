package com.example.metame_backend.domain.objective.infrastructure.entity;

import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(name = "mirror_monster_detections")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MirrorMonsterDetectionEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "monster_detection_id", updatable = false, nullable = false)
    private UUID monsterDetectionId;

    @Column(name = "mirror_id", nullable = false)
    private UUID mirrorId;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;

    @Column(name = "detected_monster_count", nullable = false)
    private long detectedMonsterCount;

    public MirrorMonsterDetection toDomain() {
        return MirrorMonsterDetection.builder()
                .monsterDetectionId(monsterDetectionId)
                .mirrorId(mirrorId)
                .monsterId(monsterId)
                .detectedMonsterCount(detectedMonsterCount)
                .build();
    }

    public static MirrorMonsterDetectionEntity fromDomain(MirrorMonsterDetection detection) {
        return MirrorMonsterDetectionEntity.builder()
                .monsterDetectionId(detection.getMonsterDetectionId())
                .mirrorId(detection.getMirrorId())
                .monsterId(detection.getMonsterId())
                .detectedMonsterCount(detection.getDetectedMonsterCount())
                .build();
    }
}
