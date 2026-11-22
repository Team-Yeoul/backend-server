package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;
import com.example.metame_backend.global.config.FlywayConfig;
import com.example.metame_backend.global.config.JpaConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 PostgreSQL(Testcontainers)에서 V1~V36 마이그레이션을 적용한 뒤 동의 저장소를 왕복 검증한다.
 * Docker가 없으면 이 클래스는 건너뛴다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ConsentRepositoryAdapter.class, JpaConfig.class, FlywayConfig.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        // 전체 엔티티 validate는 기존 마이그레이션 드리프트 때문에 끈다. 동의 테이블은 실제 쓰기·읽기로 검증한다.
        "spring.jpa.hibernate.ddl-auto=none"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("동의 저장소 — 실제 PostgreSQL 통합 테스트")
class ConsentPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired ConsentRepositoryAdapter consents;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("현재 상태는 종류별로 갱신되고, 이력은 변경마다 쌓인다")
    void currentStateIsUpsertedAndHistoryAppended() {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
        LocalDateTime t1 = LocalDateTime.of(2026, 11, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 11, 2, 10, 0);

        consents.save(UserConsent.of(userId, ConsentType.SENSITIVE, true, "2026.05.10", t1));
        consents.save(UserConsent.of(userId, ConsentType.SENSITIVE, false, "2026.05.10", t2));

        UserConsent current = consents.findByUserIdAndType(userId, ConsentType.SENSITIVE).orElseThrow();
        assertThat(current.isAgreed()).isFalse();
        assertThat(current.getChangedAt()).isEqualTo(t2);
        assertThat(consents.findAllByUserId(userId)).hasSize(1);

        Integer historyCount = jdbc.queryForObject(
                "select count(*) from user_consent_histories where user_id = ?", Integer.class, userId);
        assertThat(historyCount).isEqualTo(2);
    }

    @Test
    @DisplayName("최근에 철회했다면 그 이전의 동의 이력은 3년이 지나도 지우지 않는다")
    void recentWithdrawalKeepsOlderGrantHistory() {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
        LocalDateTime now = LocalDateTime.now();

        consents.save(UserConsent.of(userId, ConsentType.SENSITIVE, true, "2026.05.10", now.minusYears(4)));
        consents.save(UserConsent.of(userId, ConsentType.SENSITIVE, false, "2026.05.10", now.minusDays(1)));
        consents.purgeWithdrawnBefore(now.minusYears(3));

        Integer historyCount = jdbc.queryForObject(
                "select count(*) from user_consent_histories where user_id = ?", Integer.class, userId);
        assertThat(historyCount).isEqualTo(2);
    }
}
