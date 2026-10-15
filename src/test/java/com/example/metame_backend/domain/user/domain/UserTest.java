package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("User 도메인 모델 테스트")
class UserTest {

    @Nested
    @DisplayName("성인 여부 확인")
    class IsAdultTest {

        // 고정 기준일 — LocalDate.now() 를 피해 시간 경과와 무관하게 결정론적으로 동작
        private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 1, 1);

        @Test
        @DisplayName("만 14세 이상이면 true를 반환한다")
        void isAdult_Over14_ReturnsTrue() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("adult@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(LocalDate.of(2010, 1, 1)) // 기준일 기준 만 16세
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdult(REFERENCE_DATE)).isTrue();
        }

        @Test
        @DisplayName("만 14세 미만이면 false를 반환한다")
        void isAdult_Under14_ReturnsFalse() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("minor@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(LocalDate.of(2014, 1, 2)) // 기준일 기준 만 11세
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdult(REFERENCE_DATE)).isFalse();
        }

        @Test
        @DisplayName("정확히 만 14세 생일이면 true를 반환한다")
        void isAdult_Exactly14_ReturnsTrue() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("exactly14@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(LocalDate.of(2012, 1, 1)) // 기준일 기준 정확히 만 14세
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdult(REFERENCE_DATE)).isTrue();
        }

        @Test
        @DisplayName("생년월일이 null이면 false를 반환한다")
        void isAdult_NullBirthDate_ReturnsFalse() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("unknown@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(null)
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdult(REFERENCE_DATE)).isFalse();
        }
    }

    @Nested
    @DisplayName("관리자 여부 확인")
    class IsAdminTest {

        @Test
        @DisplayName("ADMIN 역할이면 true를 반환한다")
        void isAdmin_AdminRole_ReturnsTrue() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("admin@example.com")
                    .passwordHash("hash")
                    .role(UserRole.ADMIN)
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdmin()).isTrue();
        }

        @Test
        @DisplayName("USER 역할이면 false를 반환한다")
        void isAdmin_UserRole_ReturnsFalse() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .createdAt(LocalDateTime.now())
                    .build();

            assertThat(user.isAdmin()).isFalse();
        }
    }

    @Nested
    @DisplayName("탈퇴 신청")
    class RequestWithdrawalTest {

        private User user() {
            return User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        @Test
        @DisplayName("탈퇴를 신청하면 deletedAt이 기록된다")
        void schedulesDeletion() {
            User withdrawn = user().requestWithdrawal(false);

            assertThat(withdrawn.isDeleted()).isTrue();
            assertThat(withdrawn.getDeletedAt()).isNotNull();
        }

        @Test
        @DisplayName("일반 삭제를 신청하면 fastDeleteRequested가 false로 기록된다")
        void normalDelete_recordsFastDeleteRequestedFalse() {
            User withdrawn = user().requestWithdrawal(false);

            assertThat(withdrawn.isFastDeleteRequested()).isFalse();
        }

        @Test
        @DisplayName("빠른 삭제를 신청하면 fastDeleteRequested가 true로 기록된다")
        void fastDelete_recordsFastDeleteRequestedTrue() {
            User withdrawn = user().requestWithdrawal(true);

            assertThat(withdrawn.isFastDeleteRequested()).isTrue();
        }

        @Test
        @DisplayName("탈퇴 신청 시 이메일이 마스킹되어 원래 이메일을 재사용할 수 있다")
        void masksEmail() {
            User withdrawn = user().requestWithdrawal(false);

            assertThat(withdrawn.getEmail()).isNotEqualTo("user@example.com");
            assertThat(withdrawn.getEmail()).contains(withdrawn.getUserId().toString());
        }
    }

    @Nested
    @DisplayName("완전 삭제 대상 여부 확인")
    class IsPurgeDueTest {

        @Test
        @DisplayName("탈퇴 후 120일이 지났으면 true를 반환한다")
        void retentionPeriodPassed_returnsTrue() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .deletedAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .build();

            assertThat(user.isPurgeDue(LocalDateTime.of(2026, 5, 2, 0, 0))).isTrue();
        }

        @Test
        @DisplayName("탈퇴 후 120일이 아직 안 지났으면 false를 반환한다")
        void retentionPeriodNotPassed_returnsFalse() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .deletedAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .build();

            assertThat(user.isPurgeDue(LocalDateTime.of(2026, 4, 30, 0, 0))).isFalse();
        }

        @Test
        @DisplayName("탈퇴 신청을 하지 않았으면 false를 반환한다")
        void notWithdrawn_returnsFalse() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .build();

            assertThat(user.isPurgeDue(LocalDateTime.now())).isFalse();
        }

        @Test
        @DisplayName("빠른 삭제를 신청했으면 30일만 지나도 true를 반환한다")
        void fastDeleteRequested_retentionIs30Days() {
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .deletedAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .fastDeleteRequested(true)
                    .build();

            assertThat(user.isPurgeDue(LocalDateTime.of(2026, 1, 29, 0, 0))).isFalse();
            assertThat(user.isPurgeDue(LocalDateTime.of(2026, 1, 31, 0, 0))).isTrue();
        }
    }
}
