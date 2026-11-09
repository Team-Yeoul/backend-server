package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** 상담 위기 감지 기록. system 도메인의 CrisisLogEntity와 같은 테이블을 쓴다. */
@Entity
@Table(name = "crisis_logs")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CounselingCrisisLogEntity {

    @Id
    @Column(name = "log_id", columnDefinition = "uuid")
    private UUID logId;

    @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Column(name = "detected_keyword", nullable = false, length = 255)
    private String detectedKeyword;

    @Column(name = "filter_stage", nullable = false, length = 20)
    private String filterStage;

    @Column(name = "action_taken", nullable = false, length = 50)
    private String actionTaken;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
