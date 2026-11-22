package com.example.metame_backend.domain.diary.infrastructure.repository;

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
@Import({MoodRecordRepositoryAdapter.class, JpaConfig.class, FlywayConfig.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none"
})
@DisplayName("Mood 저장소 — 실제 PostgreSQL 통합 테스트")
class MoodRecordPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired JdbcTemplate jdbc;
        @Autowired MoodRecordRepositoryAdapter moods;

    private UUID insertUser() {
        UUID userId = UUID.randomUUID();
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
        return userId;
    }

    @Test
    @DisplayName("같은 날짜의 기분이 이미 있으면 예외 없이 덮어쓴다(동시 첫 쓰기 포함)")
    void saveReplacesExistingDayWithoutFailing() {
        UUID userId = insertUser();
        java.time.LocalDate day = java.time.LocalDate.of(2026, 11, 20);
        // 다른 요청이 먼저 같은 날짜를 저장한 상황
        jdbc.update("insert into mood_records (user_id, mood_date, mood, updated_at) values (?, ?, ?, ?)",
                userId, day, "NEUTRAL", LocalDateTime.of(2026, 11, 20, 9, 0));

        moods.save(new com.example.metame_backend.domain.diary.domain.MoodRecord(
                userId, day, com.example.metame_backend.domain.diary.domain.Mood.PLEASANT,
                LocalDateTime.of(2026, 11, 20, 10, 0)));

        Integer count = jdbc.queryForObject("select count(*) from mood_records where user_id = ?", Integer.class, userId);
        String mood = jdbc.queryForObject("select mood from mood_records where user_id = ?", String.class, userId);
        assertThat(count).isEqualTo(1);
        assertThat(mood).isEqualTo("PLEASANT");
    }
}
