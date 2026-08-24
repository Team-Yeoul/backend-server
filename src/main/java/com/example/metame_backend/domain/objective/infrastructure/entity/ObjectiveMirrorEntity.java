package com.example.metame_backend.domain.objective.infrastructure.entity;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "objective_mirrors")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class ObjectiveMirrorEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "mirror_id", updatable = false, nullable = false)
    private UUID mirrorId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "record_id", nullable = false)
    private UUID recordId;

    @Column(name = "original_emotion", nullable = false, columnDefinition = "TEXT")
    private String originalEmotion;

    @Column(name = "objective_fact", columnDefinition = "TEXT")
    private String objectiveFact;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ObjectiveMirror toDomain() {
        return ObjectiveMirror.builder()
                .mirrorId(mirrorId)
                .userId(userId)
                .recordId(recordId)
                .originalEmotion(originalEmotion)
                .objectiveFact(objectiveFact)
                .createdAt(createdAt)
                .build();
    }

    public static ObjectiveMirrorEntity fromDomain(ObjectiveMirror mirror) {
        return ObjectiveMirrorEntity.builder()
                .mirrorId(mirror.getMirrorId())
                .userId(mirror.getUserId())
                .recordId(mirror.getRecordId())
                .originalEmotion(mirror.getOriginalEmotion())
                .objectiveFact(mirror.getObjectiveFact())
                .createdAt(mirror.getCreatedAt())
                .build();
    }
}
