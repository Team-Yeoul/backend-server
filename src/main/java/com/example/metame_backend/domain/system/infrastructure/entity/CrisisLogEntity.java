package com.example.metame_backend.domain.system.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "crisis_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class CrisisLogEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "log_id", updatable = false, nullable = false)
    private UUID logId;

    // 계정 탈퇴 후 익명화되면 NULL이 된다 (V37: ON DELETE SET NULL)
    @Column(name = "user_id", nullable = true)
    private UUID userId;

    @Column(name = "detected_keyword", nullable = false)
    private String detectedKeyword;

    /** "INPUT | OUTPUT" */
    @Column(name = "filter_stage", nullable = false)
    private String filterStage;

    /** "POPUP_SHOWN | AI_BLOCKED | SAFE_RESPONSE" */
    @Column(name = "action_taken", nullable = false)
    private String actionTaken;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
