package com.example.metame_backend.domain.notification.infrastructure.repository;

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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 PostgreSQL(Testcontainers)에서 Flyway 마이그레이션을 적용한 뒤 저장소의 SQL을 검증한다.
 * Docker가 없으면 이 클래스는 건너뛴다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({NotificationRepositoryAdapter.class, JpaConfig.class, FlywayConfig.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none"
})
@DisplayName("알림 저장소 — 실제 PostgreSQL 통합 테스트")
class NotificationPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired JdbcTemplate jdbc;
        @Autowired NotificationRepositoryAdapter notifications;

    private UUID insertUser() {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
        return userId;
    }

    @Test
    @DisplayName("같은 dedupe 키는 두 번째부터 예외 없이 저장되지 않는다")
    void duplicateDedupeKeyIsIgnoredWithoutError() {
        UUID userId = insertUser();
        LocalDateTime now = LocalDateTime.of(2026, 11, 22, 21, 0);
        var first = new com.example.metame_backend.domain.notification.domain.Notification(
                UUID.randomUUID(), userId, com.example.metame_backend.domain.notification.domain.NotificationType.RECORD_REMINDER,
                "t", "b", null, "REMINDER:2026-11-22", now, null);
        var second = new com.example.metame_backend.domain.notification.domain.Notification(
                UUID.randomUUID(), userId, com.example.metame_backend.domain.notification.domain.NotificationType.RECORD_REMINDER,
                "t", "b", null, "REMINDER:2026-11-22", now, null);

        assertThat(notifications.insertIfAbsent(first)).isTrue();
        assertThat(notifications.insertIfAbsent(second)).isFalse();
        var noKey = new com.example.metame_backend.domain.notification.domain.Notification(
                UUID.randomUUID(), userId, com.example.metame_backend.domain.notification.domain.NotificationType.FRIEND_RESPONSE,
                "t", "b", "target", null, now, null);
        assertThat(notifications.insertIfAbsent(noKey)).isTrue();

        Integer count = jdbc.queryForObject("select count(*) from notifications where user_id = ?", Integer.class, userId);
        assertThat(count).isEqualTo(2);
    }
}
