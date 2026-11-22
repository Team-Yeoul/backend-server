package com.example.metame_backend.domain.user.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/** 1개월 보관 후 파기하도록 예약된 민감정보. 사용자당 하나만 있다. */
public record SensitiveDeletionSchedule(UUID userId, LocalDateTime requestedAt, LocalDateTime executeAt) {
}
