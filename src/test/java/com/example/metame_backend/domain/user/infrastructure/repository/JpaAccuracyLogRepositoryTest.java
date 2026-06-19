package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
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
@DisplayName("JpaAccuracyLogRepository 통합 테스트")
class JpaAccuracyLogRepositoryTest {

    @Autowired private JpaAccuracyLogRepository accuracyLogRepository;
    @Autowired private TestEntityManager em;

    private UUID userId;

    @BeforeEach
    void setUp() {
        UserEntity user = em.persistFlushFind(UserEntity.builder()
                .email("accuracy@example.com").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(1995, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE).build());
        userId = user.getUserId();
    }

    private AccuracyLogEntity persistLog(int accuracyPercent) {
        return em.persistFlushFind(AccuracyLogEntity.builder()
                .userId(userId).accuracyPercent(accuracyPercent)
                .xpDelta(10.0).maeDelta(5.0).scoreBasis(ScoreBasis.RECORD_DEPTH).build());
    }

    @Test
    @DisplayName("가장 최근 정확도 로그를 조회할 수 있다")
    void findTopByUserIdOrderByCreatedAtDesc() {
        persistLog(12);
        persistLog(30);
        persistLog(45);

        Optional<AccuracyLogEntity> latest = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId);

        assertThat(latest).isPresent();
        assertThat(latest.get().getAccuracyPercent()).isEqualTo(45);
    }

    @Test
    @DisplayName("로그가 없으면 빈 Optional을 반환한다")
    void findTopByUserIdOrderByCreatedAtDesc_noLogs() {
        Optional<AccuracyLogEntity> latest = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(UUID.randomUUID());
        assertThat(latest).isEmpty();
    }

    @Test
    @DisplayName("userId로 모든 정확도 로그를 삭제할 수 있다")
    void deleteByUserId() {
        persistLog(12);
        persistLog(30);

        accuracyLogRepository.deleteByUserId(userId);
        em.flush();
        em.clear();

        Optional<AccuracyLogEntity> found = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId);
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("save() 후 createdAt이 자동으로 설정된다")
    void save_setsCreatedAt() {
        AccuracyLogEntity saved = persistLog(12);
        assertThat(saved.getCreatedAt()).isNotNull();
    }
}
