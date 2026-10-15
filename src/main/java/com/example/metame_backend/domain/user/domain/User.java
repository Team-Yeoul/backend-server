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
    @With private final String username;
    @With private final String email;
    @With private final String passwordHash;
    @With private final String googleSub;
    private final UserRole role;
    private final LocalDate birthDate;
    @With private final LocalDateTime deletedAt;
    @With private final boolean fastDeleteRequested;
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
        // google_sub도 비워야 탈퇴 후 같은 Google 계정으로 재가입할 수 있다 (unique 제약 충돌 방지)
        return this.withEmail("withdrawn_" + userId + "@deleted.metame.local")
                .withGoogleSub(null)
                .withDeletedAt(LocalDateTime.now())
                .withFastDeleteRequested(fastDelete);
    }

    public boolean isPurgeDue(LocalDateTime referenceTime) {
        if (deletedAt == null) {
            return false;
        }
        int retentionDays = fastDeleteRequested ? FAST_DELETE_RETENTION_DAYS : NORMAL_DELETE_RETENTION_DAYS;
        return !deletedAt.plusDays(retentionDays).isAfter(referenceTime);
    }
}
