package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.global.config.JpaConfig;
import org.junit.jupiter.api.BeforeEach;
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
@DisplayName("JpaUserProfileRepository 통합 테스트")
class JpaUserProfileRepositoryTest {

    @Autowired private JpaUserProfileRepository profileRepository;
    @Autowired private TestEntityManager em;

    private UUID userId;

    @BeforeEach
    void setUp() {
        UserEntity user = em.persistFlushFind(UserEntity.builder()
                .email("profile@example.com").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(1995, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE).build());
        userId = user.getUserId();
    }

    private UserProfileEntity persistProfile() {
        return em.persistFlushFind(UserProfileEntity.builder()
                .userId(userId).selfStrength("문제해결력")
                .othersFeedback("침착하다").favoriteThing("코딩")
                .aiFirstSentence("나는 코딩으로 성장하는 사람이다.").build());
    }

    @Test
    @DisplayName("userId로 프로필을 조회할 수 있다")
    void findByUserId_success() {
        persistProfile();

        Optional<UserProfileEntity> found = profileRepository.findByUserId(userId);

        assertThat(found).isPresent();
        assertThat(found.get().getSelfStrength()).isEqualTo("문제해결력");
    }

    @Test
    @DisplayName("프로필이 없으면 빈 Optional을 반환한다")
    void findByUserId_notFound() {
        Optional<UserProfileEntity> found = profileRepository.findByUserId(UUID.randomUUID());
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("userId로 프로필 존재 여부를 확인할 수 있다")
    void existsByUserId() {
        persistProfile();

        assertThat(profileRepository.existsByUserId(userId)).isTrue();
        assertThat(profileRepository.existsByUserId(UUID.randomUUID())).isFalse();
    }

    @Test
    @DisplayName("userId로 프로필을 삭제할 수 있다")
    void deleteByUserId() {
        persistProfile();

        profileRepository.deleteByUserId(userId);
        em.flush();
        em.clear();

        assertThat(profileRepository.findByUserId(userId)).isEmpty();
    }
}
