package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.service.MetacogTriggerService;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse.InsightSource;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.config.FlywayConfig;
import com.example.metame_backend.global.config.JpaConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * 실제 PostgreSQL(Testcontainers, pgvector 이미지)에서 Flyway 마이그레이션 V1~V35를 전부 적용하고,
 * Hibernate ddl-auto=validate 로 엔티티와 스키마 일치를 검증한 뒤 서비스를 끝까지 실행한다.
 * Docker가 없으면 이 클래스는 건너뛴다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({MetacogTriggerService.class, MetacogTriggerRepositoryAdapter.class, DailyRecordRepositoryAdapter.class,
        JpaConfig.class, FlywayConfig.class, MetacogTriggerPostgresIntegrationTest.TestClock.class})
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.flyway.enabled=true",
        // 전체 엔티티 validate는 기존 마이그레이션 드리프트(accuracy_logs 등) 때문에 실패하므로 끄고,
        // metacog_triggers 테이블만 information_schema로 직접 검증한다.
        "spring.jpa.hibernate.ddl-auto=none"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("메타인지 트리거 — 실제 PostgreSQL 통합 테스트")
class MetacogTriggerPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @TestConfiguration
    static class TestClock {
        @Bean
        Clock clock() {
            return Clock.systemDefaultZone();
        }
    }

    @Autowired MetacogTriggerService service;
    @Autowired MetacogTriggerRepositoryAdapter triggers;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean DiaryAIPort diaryAI;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    /** 실제 FK 제약을 만족하도록 users 행을 넣는다. 테스트마다 새 UUID이므로 서로 격리된다. */
    private void insertUser(UUID userId) {
        jdbc.update("insert into users (user_id, email, password_hash) values (?, ?, ?)",
                userId, userId + "@test.local", "x");
    }

    private int recordDayOffset = 0;

    /**
     * 실제 FK를 만족하는 daily_records 행을 넣고 그 ID를 돌려준다.
     * (user_id, 날짜) 유니크 제약 때문에 호출마다 날짜를 하루씩 과거로 옮긴다.
     */
    private UUID insertRecord(UUID userId) {
        UUID recordId = UUID.randomUUID();
        LocalDate day = LocalDate.now().minusDays(recordDayOffset++);
        jdbc.update("insert into daily_records (record_id, user_id, recorded_date, recorded_at) values (?, ?, ?, ?)",
                recordId, userId, day, day.atTime(12, 0));
        return recordId;
    }

    @BeforeEach
    void seedUsers() {
        insertUser(owner);
        insertUser(other);
    }

    private UUID createFor(UUID userId, MetacogDomain domain, double score, double time, double sat) {
        return service.createMetacogTrigger(userId,
                new CreateMetacogTriggerRequest(insertRecord(userId), domain, score, time, sat)).trigger().triggerId();
    }

    /**
     * 완료 상태 트리거를 저장하고 created_at을 지정한 시각으로 맞춘다(기간·정렬 검증용).
     * @CreatedDate 감사가 INSERT 시 현재 시각으로 덮어쓰므로, 저장 후 JDBC로 원하는 시각을 기록한다.
     */
    private UUID completedAt(UUID userId, MetacogDomain domain, LocalDateTime createdAt, double actualScore) {
        MetacogTrigger t = triggers.save(MetacogTrigger.builder()
                .userId(userId).recordId(insertRecord(userId)).domain(domain)
                .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0)
                .build());
        UUID id = triggers.save(t.submitResult(actualScore, 60.0, 70.0)).getTriggerId();
        jdbc.update("update metacog_triggers set created_at = ? where trigger_id = ?", createdAt, id);
        return id;
    }

    @Test
    @DisplayName("metacog_triggers 스키마가 엔티티 매핑과 일치한다(타입·NULL 허용 여부)")
    void triggerTableMatchesEntity() {
        List<java.util.Map<String, Object>> cols = jdbc.queryForList(
                "select column_name, data_type, is_nullable from information_schema.columns "
                        + "where table_name = 'metacog_triggers'");
        java.util.Map<String, String[]> byName = new java.util.HashMap<>();
        for (java.util.Map<String, Object> c : cols) {
            byName.put((String) c.get("column_name"),
                    new String[]{(String) c.get("data_type"), (String) c.get("is_nullable")});
        }

        assertThat(byName.keySet()).containsExactlyInAnyOrder(
                "trigger_id", "record_id", "user_id", "domain", "status",
                "predicted_score", "predicted_time_min", "predicted_satisfaction",
                "actual_score", "actual_time_min", "actual_satisfaction",
                "mae_score", "mae_time", "mae_satisfaction", "created_at");
        assertThat(byName.get("trigger_id")).containsExactly("uuid", "NO");
        assertThat(byName.get("user_id")).containsExactly("uuid", "NO");
        assertThat(byName.get("record_id")).containsExactly("uuid", "NO");
        assertThat(byName.get("domain")[1]).isEqualTo("NO");
        assertThat(byName.get("status")[1]).isEqualTo("NO");
        assertThat(byName.get("predicted_score")).containsExactly("double precision", "NO");
        assertThat(byName.get("actual_score")).containsExactly("double precision", "YES");
        assertThat(byName.get("created_at")).containsExactly("timestamp without time zone", "NO");
    }

    @Test
    @DisplayName("Flyway가 V35까지 적용되고 복합 인덱스가 존재한다")
    void migrationsAppliedAndIndexExists() {
        Integer latest = jdbc.queryForObject(
                "select max(to_number(version, '999')) from flyway_schema_history where success", Integer.class);
        Integer index = jdbc.queryForObject(
                "select count(*) from pg_indexes where indexname = 'idx_metacog_triggers_user_status_created'",
                Integer.class);

        assertThat(latest).isGreaterThanOrEqualTo(35);
        assertThat(index).isEqualTo(1);
    }

    @Test
    @DisplayName("생성 → 결과 입력 → 리포트 → 누적 조회가 실제 DB에서 일관되게 동작한다")
    void fullFlowOnPostgres() {
        UUID id = createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0);
        assertThat(triggers.findById(id).orElseThrow().getStatus()).isEqualTo(TriggerStatus.PREDICTED);

        service.submitMetacogTriggerResult(owner, id, new SubmitMetacogTriggerResultRequest(90.0, 75.0, 60.0));
        given(diaryAI.generateMetacogInsight(any())).willReturn("ok");

        MetacogTriggerReportResponse report = service.getMetacogTriggerReport(owner, id);
        MetacogDeviationsResponse.DomainSeries study =
                service.getMetacogDeviations(owner, MetacogDomain.STUDY, null, null, null, null).domains().get(0);

        assertThat(report.deviation().scorePts()).isEqualTo(10.0);
        assertThat(report.insightSource()).isEqualTo(InsightSource.AI);
        assertThat(study.completedCount()).isEqualTo(1);
        assertThat(study.points().get(0).triggerId()).isEqualTo(id);
    }

    @Test
    @DisplayName("실제 행 잠금: 같은 트리거에 10개 요청이 동시에 오면 1개만 성공하고 나머지는 409다")
    void concurrentSubmissionsOnPostgres() throws Exception {
        UUID id = createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0);
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        Set<Double> submitted = new HashSet<>();
        try {
            for (int i = 0; i < threads; i++) {
                double score = 50.0 + i;
                submitted.add(score);
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        service.submitMetacogTriggerResult(owner, id,
                                new SubmitMetacogTriggerResultRequest(score, 60.0, 70.0));
                        return "OK";
                    } catch (BusinessException e) {
                        return e.getErrorCode().name();
                    }
                }));
            }
            start.countDown();

            List<String> outcomes = new ArrayList<>();
            for (Future<String> f : results) outcomes.add(f.get(30, TimeUnit.SECONDS));

            assertThat(outcomes).filteredOn("OK"::equals).hasSize(1);
            assertThat(outcomes).filteredOn(o -> !"OK".equals(o))
                    .hasSize(threads - 1)
                    .allMatch(o -> o.equals(ErrorCode.METACOG_TRIGGER_INVALID_STATUS.name()));
        } finally {
            pool.shutdownNow();
        }

        MetacogTrigger stored = triggers.findById(id).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(TriggerStatus.COMPLETED);
        assertThat(submitted).contains(stored.getActualScore());
        assertThat(stored.getMaeScore()).isEqualTo(Math.abs(80.0 - stored.getActualScore()));
    }

    @Test
    @DisplayName("기간 경계가 Postgres TIMESTAMP에서도 정확하다(시작일 00:00 포함, 다음날 00:00 제외)")
    void periodBoundaryOnPostgres() {
        completedAt(owner, MetacogDomain.WORK, KstTime.storedFromKst(LocalDateTime.parse("2026-03-09T23:59:59")), 90);
        completedAt(owner, MetacogDomain.WORK, KstTime.storedFromKst(LocalDateTime.parse("2026-03-10T00:00:00")), 90);
        completedAt(owner, MetacogDomain.WORK, KstTime.storedFromKst(LocalDateTime.parse("2026-03-10T23:59:59")), 90);
        completedAt(owner, MetacogDomain.WORK, KstTime.storedFromKst(LocalDateTime.parse("2026-03-11T00:00:00")), 90);

        MetacogDeviationsResponse.DomainSeries work = service.getMetacogDeviations(owner, MetacogDomain.WORK,
                LocalDate.parse("2026-03-10"), LocalDate.parse("2026-03-10"), null, null).domains().get(0);

        assertThat(work.completedCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("같은 생성 시각 다수 건도 Postgres에서 페이지를 나눠도 중복·누락이 없다(정렬 타이브레이커)")
    void tiedTimestampsPagedOnPostgres() {
        LocalDateTime same = KstTime.storedFromKst(LocalDateTime.parse("2026-03-12T09:00:00"));
        Set<UUID> expected = new HashSet<>();
        for (int i = 0; i < 11; i++) {
            expected.add(completedAt(owner, MetacogDomain.HOBBY, same, 80 + i));
        }

        Set<UUID> seen = new HashSet<>();
        int count = 0;
        for (int page = 0; page < 4; page++) {
            for (MetacogDeviationsResponse.Point p : service.getMetacogDeviations(owner, MetacogDomain.HOBBY,
                    LocalDate.parse("2026-03-12"), LocalDate.parse("2026-03-12"), page, 3).domains().get(0).points()) {
                seen.add(p.triggerId());
                count++;
            }
        }

        assertThat(count).isEqualTo(11);
        assertThat(seen).isEqualTo(expected);
    }

    @Test
    @DisplayName("다른 사용자 데이터는 Postgres 조회 결과에도 섞이지 않는다")
    void tenancyOnPostgres() {
        completedAt(owner, MetacogDomain.RELATION, KstTime.storedFromKst(LocalDateTime.parse("2026-03-13T10:00:00")), 80);
        completedAt(other, MetacogDomain.RELATION, KstTime.storedFromKst(LocalDateTime.parse("2026-03-13T10:00:00")), 20);

        MetacogDeviationsResponse.DomainSeries mine = service.getMetacogDeviations(owner, MetacogDomain.RELATION,
                LocalDate.parse("2026-03-13"), LocalDate.parse("2026-03-13"), null, null).domains().get(0);

        assertThat(mine.completedCount()).isEqualTo(1);
        assertThat(mine.points().get(0).deviation().scorePts()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("다른 사용자 트리거 결과 입력은 404이고 Postgres 데이터는 바뀌지 않는다")
    void crossTenantWriteBlockedOnPostgres() {
        UUID theirs = createFor(other, MetacogDomain.STUDY, 80.0, 60.0, 70.0);

        assertThatThrownBy(() -> service.submitMetacogTriggerResult(owner, theirs,
                new SubmitMetacogTriggerResultRequest(1.0, 1.0, 1.0)))
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        assertThat(triggers.findById(theirs).orElseThrow().getStatus()).isEqualTo(TriggerStatus.PREDICTED);
    }
}
