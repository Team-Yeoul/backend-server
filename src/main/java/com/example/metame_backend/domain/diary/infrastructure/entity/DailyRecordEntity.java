package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.DailyRecord;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "daily_records")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class DailyRecordEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "record_id", updatable = false, nullable = false)
    private UUID recordId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @CreatedDate
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "recorded_date", nullable = false, updatable = false)
    private LocalDate recordedDate;

    public DailyRecord toDomain() {
        return DailyRecord.builder()
                .recordId(recordId)
                .userId(userId)
                .createdAt(createdAt)
                .recordedAt(createdAt)
                .recordedDate(recordedDate)
                .build();
    }

    public static DailyRecordEntity fromDomain(DailyRecord record) {
        return DailyRecordEntity.builder()
                .recordId(record.getRecordId())
                .userId(record.getUserId())
                .createdAt(record.getRecordedAt() != null ? record.getRecordedAt() : record.getCreatedAt())
                .recordedDate(record.getRecordDate())
                .build();
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (recordedDate == null) {
            recordedDate = createdAt.toLocalDate();
        }
    }
}
