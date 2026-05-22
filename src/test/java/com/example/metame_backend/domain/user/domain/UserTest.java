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

        @Test
        @DisplayName("만 14세 이상이면 true를 반환한다")
        void isAdult_Over14_ReturnsTrue() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("adult@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(LocalDate.now().minusYears(15))
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isAdult()).isTrue();
        }

        @Test
        @DisplayName("만 14세 미만이면 false를 반환한다")
        void isAdult_Under14_ReturnsFalse() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("minor@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(LocalDate.now().minusYears(13))
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isAdult()).isFalse();
        }

        @Test
        @DisplayName("생년월일이 null이면 false를 반환한다")
        void isAdult_NullBirthDate_ReturnsFalse() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("unknown@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .birthDate(null)
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isAdult()).isFalse();
        }
    }

    @Nested
    @DisplayName("관리자 여부 확인")
    class IsAdminTest {

        @Test
        @DisplayName("ADMIN 역할이면 true를 반환한다")
        void isAdmin_AdminRole_ReturnsTrue() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("admin@example.com")
                    .passwordHash("hash")
                    .role(UserRole.ADMIN)
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isAdmin()).isTrue();
        }

        @Test
        @DisplayName("USER 역할이면 false를 반환한다")
        void isAdmin_UserRole_ReturnsFalse() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("user@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isAdmin()).isFalse();
        }
    }

    @Nested
    @DisplayName("프리미엄 구독 여부 확인")
    class IsPremiumOrHigherTest {

        @Test
        @DisplayName("PREMIUM 구독자면 true를 반환한다")
        void isPremiumOrHigher_Premium_ReturnsTrue() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("premium@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .subscriptionTier(SubscriptionTier.PREMIUM)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isPremiumOrHigher()).isTrue();
        }

        @Test
        @DisplayName("SUPER 구독자면 true를 반환한다")
        void isPremiumOrHigher_Super_ReturnsTrue() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("super@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .subscriptionTier(SubscriptionTier.SUPER)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isPremiumOrHigher()).isTrue();
        }

        @Test
        @DisplayName("FREE 구독자면 false를 반환한다")
        void isPremiumOrHigher_Free_ReturnsFalse() {
            // given
            User user = User.builder()
                    .userId(UUID.randomUUID())
                    .email("free@example.com")
                    .passwordHash("hash")
                    .role(UserRole.USER)
                    .subscriptionTier(SubscriptionTier.FREE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(user.isPremiumOrHigher()).isFalse();
        }
    }
}
