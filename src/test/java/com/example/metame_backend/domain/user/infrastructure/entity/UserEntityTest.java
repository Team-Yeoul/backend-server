package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserEntity 단위 테스트")
class UserEntityTest {

    private UserEntity buildEntity() {
        return UserEntity.builder()
                .userId(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(1995, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE)
                .build();
    }

    @Test
    @DisplayName("toDomain()은 모든 필드를 도메인 객체로 변환한다")
    void toDomain() {
        UserEntity entity = buildEntity();

        User domain = entity.toDomain();

        assertThat(domain.getEmail()).isEqualTo(entity.getEmail());
        assertThat(domain.getRole()).isEqualTo(UserRole.USER);
        assertThat(domain.getSubscriptionTier()).isEqualTo(SubscriptionTier.FREE);
    }

    @Test
    @DisplayName("fromDomain()은 도메인 객체로부터 Entity를 생성한다")
    void fromDomain() {
        User domain = User.builder()
                .userId(UUID.randomUUID())
                .email("from@example.com")
                .passwordHash("hash")
                .role(UserRole.ADMIN)
                .birthDate(LocalDate.of(1990, 6, 15))
                .subscriptionTier(SubscriptionTier.PREMIUM)
                .build();

        UserEntity entity = UserEntity.fromDomain(domain);

        assertThat(entity.getEmail()).isEqualTo("from@example.com");
        assertThat(entity.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(entity.getSubscriptionTier()).isEqualTo(SubscriptionTier.PREMIUM);
    }

    @Test
    @DisplayName("updateEmail()은 이메일을 변경한다")
    void updateEmail() {
        UserEntity entity = buildEntity();
        entity.updateEmail("new@example.com");
        assertThat(entity.getEmail()).isEqualTo("new@example.com");
    }

    @Test
    @DisplayName("updatePasswordHash()는 비밀번호 해시를 변경한다")
    void updatePasswordHash() {
        UserEntity entity = buildEntity();
        entity.updatePasswordHash("newHash");
        assertThat(entity.getPasswordHash()).isEqualTo("newHash");
    }

    @Test
    @DisplayName("기본 role은 USER이다")
    void defaultRole() {
        UserEntity entity = UserEntity.builder()
                .email("default@example.com")
                .passwordHash("hash")
                .build();
        assertThat(entity.getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    @DisplayName("기본 subscriptionTier는 FREE이다")
    void defaultSubscriptionTier() {
        UserEntity entity = UserEntity.builder()
                .email("default@example.com")
                .passwordHash("hash")
                .build();
        assertThat(entity.getSubscriptionTier()).isEqualTo(SubscriptionTier.FREE);
    }
}
