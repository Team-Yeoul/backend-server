package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.global.config.JpaConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(JpaConfig.class)
@DisplayName("JpaNicknameRepository 통합 테스트")
class JpaNicknameRepositoryTest {

    @Autowired private JpaNicknameRepository nicknameRepository;
    @Autowired private TestEntityManager em;

    private UUID userId;

    @BeforeEach
    void setUp() {
        UserEntity user = em.persistFlushFind(UserEntity.builder()
                .email("user@example.com").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(1995, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE).build());
        userId = user.getUserId();

        em.persist(NicknameEntity.builder().userId(userId).nicknameType(NicknameType.SELF)
                .nickname("탐구자").reason("이유1").createdBy(userId).build());
        em.persist(NicknameEntity.builder().userId(userId).nicknameType(NicknameType.OTHERS)
                .nickname("행동대장").reason("이유2").createdBy(UUID.randomUUID()).build());
        em.flush();
    }

    @Test
    @DisplayName("userId로 별명 전체 목록을 조회할 수 있다")
    void findByUserId() {
        Page<NicknameEntity> page = nicknameRepository.findByUserId(userId, PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(2);
    }

    @Test
    @DisplayName("userId와 타입으로 별명을 필터링할 수 있다")
    void findByUserIdAndNicknameType() {
        Page<NicknameEntity> page = nicknameRepository.findByUserIdAndNicknameType(
                userId, NicknameType.SELF, PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getNicknameType()).isEqualTo(NicknameType.SELF);
    }

    @Test
    @DisplayName("userId로 별명을 전체 삭제할 수 있다")
    void deleteByUserId() {
        nicknameRepository.deleteByUserId(userId);
        em.flush();
        em.clear();

        Page<NicknameEntity> page = nicknameRepository.findByUserId(userId, PageRequest.of(0, 10));
        assertThat(page.getContent()).isEmpty();
    }
}
