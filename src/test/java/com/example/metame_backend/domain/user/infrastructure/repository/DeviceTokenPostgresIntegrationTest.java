package com.example.metame_backend.domain.user.infrastructure.repository;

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
@Import({DeviceTokenRepositoryAdapter.class, JpaConfig.class, FlywayConfig.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none"
})
@DisplayName("기기 토큰 저장소 — 실제 PostgreSQL 통합 테스트")
class DeviceTokenPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired JdbcTemplate jdbc;
        @Autowired DeviceTokenRepositoryAdapter tokens;

    private UUID insertUser() {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
        return userId;
    }

    @Test
    @DisplayName("이미 등록된 토큰을 다른 사용자가 등록하면 기기 소유자가 바뀌고 한 행만 남는다")
    void sameTokenMovesToNewOwner() {
        UUID first = insertUser();
        UUID second = insertUser();
        tokens.upsert(first, "tok-x", "ANDROID", LocalDateTime.of(2026, 11, 20, 9, 0));

        tokens.upsert(second, "tok-x", "IOS", LocalDateTime.of(2026, 11, 21, 9, 0));

        Integer count = jdbc.queryForObject("select count(*) from device_tokens where token = ?", Integer.class, "tok-x");
        UUID owner = jdbc.queryForObject("select user_id from device_tokens where token = ?", UUID.class, "tok-x");
        String platform = jdbc.queryForObject("select platform from device_tokens where token = ?", String.class, "tok-x");
        assertThat(count).isEqualTo(1);
        assertThat(owner).isEqualTo(second);
        assertThat(platform).isEqualTo("IOS");
    }
}
