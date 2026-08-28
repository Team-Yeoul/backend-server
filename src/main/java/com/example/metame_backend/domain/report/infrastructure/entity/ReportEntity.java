package com.example.metame_backend.domain.report.infrastructure.entity;

import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReportEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "report_id", updatable = false, nullable = false)
    private UUID reportId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 30)
    private ReportType reportType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> content;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "accuracy")
    private Double accuracy;

    @Column(name = "nickname_unlocked", nullable = false)
    private Boolean nicknameUnlocked;

    @Column(name = "nickname_self")
    private String nicknameSelf;

    @Column(name = "nickname_others")
    private String nicknameOthers;

    @Column(name = "nickname_ai")
    private String nicknameAI;

    @Column(name = "day_zero_unlocked", nullable = false)
    private Boolean dayZeroUnlocked;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Report toDomain() {
        return Report.builder()
                .reportId(reportId)
                .userId(userId)
                .reportType(reportType)
                .content(content)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .accuracy(accuracy)
                .nicknameUnlocked(nicknameUnlocked)
                .nicknameSelf(nicknameSelf)
                .nicknameOthers(nicknameOthers)
                .nicknameAI(nicknameAI)
                .dayZeroUnlocked(dayZeroUnlocked)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }

    public static ReportEntity fromDomain(Report report) {
        return ReportEntity.builder()
                .reportId(report.getReportId())
                .userId(report.getUserId())
                .reportType(report.getReportType())
                .content(report.getContent())
                .periodStart(report.getPeriodStart())
                .periodEnd(report.getPeriodEnd())
                .accuracy(report.getAccuracy())
                .nicknameUnlocked(Boolean.TRUE.equals(report.getNicknameUnlocked()))
                .nicknameSelf(report.getNicknameSelf())
                .nicknameOthers(report.getNicknameOthers())
                .nicknameAI(report.getNicknameAI())
                .dayZeroUnlocked(Boolean.TRUE.equals(report.getDayZeroUnlocked()))
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .build();
    }

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
