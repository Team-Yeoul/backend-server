package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class User {

    private static final int FAST_DELETE_RETENTION_DAYS = 30;
    private static final int NORMAL_DELETE_RETENTION_DAYS = 120;

    private final UUID userId;
    private final String username;
    @With private final String email;
    @With private final String passwordHash;
    private final UserRole role;
    private final LocalDate birthDate;
    @With private final LocalDateTime deletedAt;
    @With private final LocalDateTime purgeScheduledAt;
    private final LocalDateTime guardianConsentAt;
    private final LocalDateTime createdAt;

    public boolean isAdult() {
        return isAdult(LocalDate.now());
    }

    public boolean isAdult(LocalDate referenceDate) {
        if (birthDate == null) {
            return false;
        }
        return !birthDate.plusYears(14).isAfter(referenceDate);
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    // 탈퇴 신청 — 데이터는 즉시 삭제되지 않고 보관 기간(빠른 삭제 30일 / 일반 삭제 120일) 후 배치로 완전 삭제된다
    public User requestWithdrawal(boolean fastDelete) {
        LocalDateTime requestedAt = LocalDateTime.now();
        int retentionDays = fastDelete ? FAST_DELETE_RETENTION_DAYS : NORMAL_DELETE_RETENTION_DAYS;
        return this.withEmail("withdrawn_" + userId + "@deleted.metame.local")
                .withDeletedAt(requestedAt)
                .withPurgeScheduledAt(requestedAt.plusDays(retentionDays));
    }

    public boolean isPurgeDue(LocalDateTime referenceTime) {
        return purgeScheduledAt != null && !purgeScheduledAt.isAfter(referenceTime);
    }
}
