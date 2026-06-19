package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.global.config.JpaConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(JpaConfig.class)
@DisplayName("JpaUserRepository 통합 테스트")
class JpaUserRepositoryTest {

    @Autowired private JpaUserRepository userRepository;
    @Autowired private TestEntityManager em;

    private UserEntity persistUser(String email) {
        UserEntity entity = UserEntity.builder()
                .email(email)
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(1995, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE)
                .build();
        return em.persistFlushFind(entity);
    }

    @Test
    @DisplayName("이메일로 사용자를 조회할 수 있다")
    void findByEmail_success() {
        persistUser("find@example.com");

        Optional<UserEntity> found = userRepository.findByEmail("find@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("find@example.com");
    }

    @Test
    @DisplayName("존재하지 않는 이메일 조회 시 빈 Optional을 반환한다")
    void findByEmail_notFound() {
        Optional<UserEntity> found = userRepository.findByEmail("notexist@example.com");
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("이메일 존재 여부를 확인할 수 있다")
    void existsByEmail() {
        persistUser("exists@example.com");

        assertThat(userRepository.existsByEmail("exists@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("notexist@example.com")).isFalse();
    }

    @Test
    @DisplayName("저장된 사용자는 이메일로 조회할 수 있다")
    void findByEmail_afterPersist() {
        persistUser("byid@example.com");

        Optional<UserEntity> found = userRepository.findByEmail("byid@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("byid@example.com");
    }

    @Test
    @DisplayName("save() 후 createdAt이 자동으로 설정된다")
    void save_setsCreatedAt() {
        UserEntity saved = persistUser("audit@example.com");
        assertThat(saved.getCreatedAt()).isNotNull();
    }
}
