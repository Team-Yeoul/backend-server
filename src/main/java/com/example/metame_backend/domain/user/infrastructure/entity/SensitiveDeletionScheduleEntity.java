package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "sensitive_deletion_schedules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class SensitiveDeletionScheduleEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "execute_at", nullable = false)
    private LocalDateTime executeAt;

    public SensitiveDeletionSchedule toDomain() {
        return new SensitiveDeletionSchedule(userId, requestedAt, executeAt);
    }

    public static SensitiveDeletionScheduleEntity fromDomain(SensitiveDeletionSchedule schedule) {
        return SensitiveDeletionScheduleEntity.builder()
                .userId(schedule.userId())
                .requestedAt(schedule.requestedAt())
                .executeAt(schedule.executeAt())
                .build();
    }
}
