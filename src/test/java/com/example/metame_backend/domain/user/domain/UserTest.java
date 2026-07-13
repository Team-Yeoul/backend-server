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
}
