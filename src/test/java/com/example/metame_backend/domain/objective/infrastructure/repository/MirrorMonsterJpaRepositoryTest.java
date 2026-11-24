package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import com.example.metame_backend.global.config.FlywayConfig;
import com.example.metame_backend.global.config.JpaConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 PostgreSQL(Testcontainers)에서 Flyway 마이그레이션(시드 몬스터 포함)을 적용한 뒤 도감용 쿼리를 검증한다.
 * mirror_monsters는 jsonb 컬럼이 있어 H2로는 만들 수 없다. Docker가 없으면 이 클래스는 건너뛴다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({JpaConfig.class, FlywayConfig.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none"
})
@DisplayName("MirrorMonsterJpaRepository — 실제 PostgreSQL 통합 테스트")
class MirrorMonsterJpaRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired MirrorMonsterJpaRepository repository;
    @Autowired JdbcTemplate jdbc;

    private long countWithIconInDb() {
        return jdbc.queryForObject(
                "select count(*) from mirror_monsters where icon_url is not null and btrim(icon_url) <> ''", Long.class);
    }

    @Test
    @DisplayName("아이콘이 null이거나 공백인 몬스터는 빼고, 전체 개수도 아이콘 있는 몬스터만 센다")
    void findAllWithIcon_excludesNullAndBlankIcons() {
        UUID blanked = jdbc.queryForObject(
                "select monster_id from mirror_monsters where icon_url is not null and btrim(icon_url) <> '' limit 1",
                UUID.class);
        UUID nulled = jdbc.queryForObject(
                "select monster_id from mirror_monsters where icon_url is not null and btrim(icon_url) <> '' "
                        + "and monster_id <> ? limit 1", UUID.class, blanked);
        jdbc.update("update mirror_monsters set icon_url = '   ' where monster_id = ?", blanked);
        jdbc.update("update mirror_monsters set icon_url = null where monster_id = ?", nulled);
        long expected = countWithIconInDb();

        var all = repository.findAllWithIcon(PageRequest.of(0, 1000));
        var firstPage = repository.findAllWithIcon(PageRequest.of(0, 1));

        assertThat(all.getTotalElements()).isEqualTo(expected);
        assertThat(all.getContent()).extracting(MirrorMonsterEntity::getMonsterId).doesNotContain(blanked, nulled);
        assertThat(all.getContent()).allSatisfy(monster -> assertThat(monster.getIconUrl()).isNotBlank());
        assertThat(firstPage.getContent()).hasSize(1);
        assertThat(firstPage.getTotalElements()).isEqualTo(expected);
    }
}
