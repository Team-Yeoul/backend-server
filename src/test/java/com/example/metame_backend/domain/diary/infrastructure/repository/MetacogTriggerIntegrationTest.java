package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.service.MetacogTriggerService;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
import com.example.metame_backend.global.config.JpaConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
 * 실제 H2 DB와 실제 어댑터(JPA)로 서비스를 끝까지 실행한다. 테스트 클래스는 트랜잭션을 열지 않고,
 * 각 서비스 호출이 자기 트랜잭션에서 커밋되어야 잠금 경합과 가시성이 실제로 드러난다.
 */
@DataJpaTest
@Import({MetacogTriggerService.class, MetacogTriggerRepositoryAdapter.class, JpaConfig.class, MetacogTriggerIntegrationTest.TestClock.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("메타인지 트리거 통합 테스트 (실제 DB)")
class MetacogTriggerIntegrationTest {

    /** 서비스의 "오늘" 계산을 DB created_at(JVM 기본 시간대)과 같은 기준으로 맞춘다. */
    @TestConfiguration
    static class TestClock {
        @Bean
        Clock clock() {
            return Clock.systemDefaultZone();
        }
    }

    @Autowired MetacogTriggerService service;
    @Autowired MetacogTriggerRepositoryAdapter triggers;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean DailyRecordRepositoryPort dailyRecords;
    @MockitoBean DiaryAIPort diaryAI;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    private DailyRecord recordOf(UUID userId) {
        UUID recordId = UUID.randomUUID();
        DailyRecord record = DailyRecord.builder().recordId(recordId).userId(userId).recordedDate(LocalDate.now()).build();
        given(dailyRecords.findById(recordId)).willReturn(Optional.of(record));
        return record;
    }

    private MetacogTriggerResponse createFor(UUID userId, MetacogDomain domain, double score, double time, double sat) {
        UUID recordId = recordOf(userId).getRecordId();
        return service.createMetacogTrigger(userId,
                new CreateMetacogTriggerRequest(recordId, domain, score, time, sat));
    }

    private UUID createdId(MetacogTriggerResponse response) {
        return response.trigger().triggerId();
    }

    private void completeFor(UUID userId, UUID triggerId, double score, double time, double sat) {
        service.submitMetacogTriggerResult(userId, triggerId,
                new SubmitMetacogTriggerResultRequest(score, time, sat));
    }

    /** 대량 시드: 한 트랜잭션에 넣어 빠르게 채운다. */
    private void seedCompleted(UUID userId, MetacogDomain domain, int count) {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        LocalDateTime base = LocalDateTime.now(java.time.ZoneOffset.UTC).minusDays(1);
        tx.executeWithoutResult(status -> {
            for (int i = 0; i < count; i++) {
                MetacogTrigger t = MetacogTrigger.builder()
                        .userId(userId)
                        .recordId(UUID.randomUUID())
                        .domain(domain)
                        .predictedScore(80.0)
                        .predictedTimeMin(60.0)
                        .predictedSatisfaction(70.0)
                        .createdAt(base.plusSeconds(i))
                        .build()
                        .submitResult(80.0 + (i % 5), 60.0, 70.0);
                triggers.save(t);
            }
        });
    }

    @Nested
    @DisplayName("동시성")
    class Concurrency {

        @Test
        @DisplayName("같은 트리거에 10개 요청이 동시에 결과를 입력하면 정확히 1개만 성공하고 나머지는 409다")
        void concurrentResultSubmissions_onlyOneWins() throws Exception {
            UUID triggerId = createdId(createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0));
            int threads = 10;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            List<Double> submitted = new ArrayList<>();
            try {
                for (int i = 0; i < threads; i++) {
                    double score = 50.0 + i;
                    submitted.add(score);
                    results.add(pool.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        try {
                            service.submitMetacogTriggerResult(owner, triggerId,
                                    new SubmitMetacogTriggerResultRequest(score, 60.0, 70.0));
                            return "OK";
                        } catch (BusinessException e) {
                            return e.getErrorCode().name();
                        }
                    }));
                }
                start.countDown();

                List<String> outcomes = new ArrayList<>();
                for (Future<String> f : results) outcomes.add(f.get(20, TimeUnit.SECONDS));

                assertThat(outcomes).filteredOn("OK"::equals).hasSize(1);
                assertThat(outcomes).filteredOn(o -> !"OK".equals(o))
                        .hasSize(threads - 1)
                        .allMatch(o -> o.equals(ErrorCode.METACOG_TRIGGER_INVALID_STATUS.name()));
            } finally {
                pool.shutdownNow();
            }

            MetacogTrigger stored = triggers.findById(triggerId).orElseThrow();
            assertThat(stored.getStatus()).isEqualTo(TriggerStatus.COMPLETED);
            assertThat(Set.copyOf(submitted)).contains(stored.getActualScore());
            // 저장된 MAE가 저장된 실제값과 정확히 일치해야 한다(부분 갱신 없음)
            assertThat(stored.getMaeScore()).isEqualTo(Math.abs(80.0 - stored.getActualScore()));
        }

        @Test
        @DisplayName("결과 입력 트랜잭션이 커밋하기 전에는 다른 요청이 같은 트리거를 읽지 못하고 기다린다")
        void rowLockBlocksConcurrentReaderUntilCommit() throws Exception {
            UUID triggerId = createdId(createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0));
            TransactionTemplate tx = new TransactionTemplate(txManager);
            CountDownLatch locked = new CountDownLatch(1);
            CountDownLatch waiterStarted = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            Future<?> holder = null;
            Future<?> waiter = null;
            try {
                // 홀더는 release 래치가 열릴 때까지 행 잠금을 쥐고 있다. 고정 대기 시간에 의존하지 않는다.
                holder = pool.submit(() -> tx.executeWithoutResult(status -> {
                    triggers.findByIdForUpdate(triggerId);
                    locked.countDown();
                    awaitQuietly(release);
                }));
                assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

                waiter = pool.submit(() -> tx.executeWithoutResult(status -> {
                    waiterStarted.countDown();
                    triggers.findByIdForUpdate(triggerId);
                }));
                assertThat(waiterStarted.await(5, TimeUnit.SECONDS)).isTrue();

                // 홀더가 아직 커밋하지 않았으므로 대기자는 끝나지 않아야 한다(TimeoutException)
                Future<?> pending = waiter;
                assertThatThrownBy(() -> pending.get(500, TimeUnit.MILLISECONDS))
                        .isInstanceOf(java.util.concurrent.TimeoutException.class);

                release.countDown();
                waiter.get(10, TimeUnit.SECONDS);
                holder.get(10, TimeUnit.SECONDS);
            } finally {
                release.countDown(); // 실패해도 홀더가 풀려 정리되도록 항상 해제한다
                pool.shutdownNow();
            }
        }

        private void awaitQuietly(CountDownLatch latch) {
            try {
                latch.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

    }

    @Nested
    @DisplayName("멱등성·재시도")
    class Idempotency {

        @Test
        @DisplayName("결과 입력을 재시도하면 두 번째는 409이고 첫 번째 저장값은 바뀌지 않는다")
        void retriedResultKeepsFirstValues() {
            UUID triggerId = createdId(createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0));
            completeFor(owner, triggerId, 90.0, 75.0, 60.0);

            assertThatThrownBy(() -> completeFor(owner, triggerId, 10.0, 5.0, 5.0))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_INVALID_STATUS));

            MetacogTrigger stored = triggers.findById(triggerId).orElseThrow();
            assertThat(stored.getActualScore()).isEqualTo(90.0);
            assertThat(stored.getActualTimeMin()).isEqualTo(75.0);
            assertThat(stored.getActualSatisfaction()).isEqualTo(60.0);
        }

        @Test
        @DisplayName("리포트 조회를 반복해도 편차는 같고 DB 상태는 바뀌지 않는다")
        void reportIsReadOnlyAndRepeatable() {
            UUID triggerId = createdId(createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0));
            completeFor(owner, triggerId, 90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willReturn("same");

            MetacogTriggerReportResponse first = service.getMetacogTriggerReport(owner, triggerId);
            MetacogTriggerReportResponse second = service.getMetacogTriggerReport(owner, triggerId);

            assertThat(second.deviation()).isEqualTo(first.deviation());
            assertThat(second.trigger()).isEqualTo(first.trigger());
            assertThat(triggers.findById(triggerId).orElseThrow().getStatus()).isEqualTo(TriggerStatus.COMPLETED);
        }

        @Test
        @DisplayName("생성 API는 멱등 키가 없어 같은 요청을 두 번 보내면 트리거가 두 개 생긴다(현재 정책 고정)")
        void createIsNotIdempotent_byCurrentPolicy() {
            UUID recordId = recordOf(owner).getRecordId();
            CreateMetacogTriggerRequest req = new CreateMetacogTriggerRequest(recordId, MetacogDomain.STUDY, 80.0, 60.0, 70.0);

            UUID a = service.createMetacogTrigger(owner, req).trigger().triggerId();
            UUID b = service.createMetacogTrigger(owner, req).trigger().triggerId();

            assertThat(a).isNotEqualTo(b);
            assertThat(triggers.findById(a)).isPresent();
            assertThat(triggers.findById(b)).isPresent();
        }
    }

    @Nested
    @DisplayName("동기화·가시성 (쓰기 직후 읽기)")
    class Consistency {

        @Test
        @DisplayName("결과 입력 직후 영역별 누적 조회에 바로 반영된다")
        void deviationsReflectCompletionImmediately() {
            UUID triggerId = createdId(createFor(owner, MetacogDomain.WORK, 80.0, 60.0, 70.0));
            assertThat(seriesOf(MetacogDomain.WORK).completedCount()).isZero();

            completeFor(owner, triggerId, 90.0, 60.0, 70.0);

            MetacogDeviationsResponse.DomainSeries work = seriesOf(MetacogDomain.WORK);
            assertThat(work.completedCount()).isEqualTo(1);
            assertThat(work.points().get(0).deviation().scorePts()).isEqualTo(10.0);
        }

        @Test
        @DisplayName("누적 그래프는 생성 시각 오름차순이며 시작부터의 누적 평균을 맞게 계산한다")
        void pointsOrderedAndCumulativeCorrect() throws InterruptedException {
            List<UUID> ids = new ArrayList<>();
            double[] actualScores = {90.0, 70.0, 90.0};
            for (double s : actualScores) {
                UUID id = createdId(createFor(owner, MetacogDomain.STUDY, 80.0, 60.0, 70.0));
                ids.add(id);
                completeFor(owner, id, s, 60.0, 70.0);
                Thread.sleep(3); // created_at 해상도 확보
            }

            List<MetacogDeviationsResponse.Point> points = seriesOf(MetacogDomain.STUDY).points();

            assertThat(points).extracting(MetacogDeviationsResponse.Point::triggerId).containsExactlyElementsOf(ids);
            assertThat(points.get(0).cumulativeAverage().scorePts()).isEqualTo(10.0);
            assertThat(points.get(1).cumulativeAverage().scorePts()).isEqualTo(0.0);
            assertThat(points.get(2).cumulativeAverage().scorePts()).isCloseTo(10.0 / 3.0, org.assertj.core.data.Offset.offset(1e-9));
        }

        @Test
        @DisplayName("다른 사용자의 완료 트리거와 PREDICTED 트리거는 누적 조회에 포함되지 않는다")
        void excludesOtherUsersAndPredicted() {
            UUID mine = createdId(createFor(owner, MetacogDomain.HOBBY, 80.0, 60.0, 70.0));
            completeFor(owner, mine, 85.0, 60.0, 70.0);
            createFor(owner, MetacogDomain.HOBBY, 80.0, 60.0, 70.0); // PREDICTED
            UUID theirs = createdId(createFor(other, MetacogDomain.HOBBY, 10.0, 60.0, 70.0));
            completeFor(other, theirs, 20.0, 60.0, 70.0);

            MetacogDeviationsResponse.DomainSeries hobby = seriesOf(MetacogDomain.HOBBY);

            assertThat(hobby.completedCount()).isEqualTo(1);
            assertThat(hobby.points()).extracting(MetacogDeviationsResponse.Point::triggerId).containsExactly(mine);
        }

        @Test
        @DisplayName("다른 사용자의 트리거 결과 입력과 리포트 조회는 모두 404이고 데이터를 바꾸지 않는다")
        void otherUsersTriggerIsUntouched() {
            UUID theirs = createdId(createFor(other, MetacogDomain.RELATION, 80.0, 60.0, 70.0));

            assertThatThrownBy(() -> completeFor(owner, theirs, 1.0, 1.0, 1.0))
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
            assertThatThrownBy(() -> service.getMetacogTriggerReport(owner, theirs))
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));

            MetacogTrigger stored = triggers.findById(theirs).orElseThrow();
            assertThat(stored.getStatus()).isEqualTo(TriggerStatus.PREDICTED);
            assertThat(stored.getActualScore()).isNull();
        }

        private MetacogDeviationsResponse.DomainSeries seriesOf(MetacogDomain domain) {
            return service.getMetacogDeviations(owner, domain, null, null, null, null).domains().get(0);
        }
    }

    @Nested
    @DisplayName("성능·대량 데이터")
    class Performance {

        @Test
        @DisplayName("완료 트리거 2,000건 + 타 사용자 2,000건에서도 정확하고 1초 안에 누적 조회가 끝난다")
        void deviationsOver2000Rows() {
            seedCompleted(owner, MetacogDomain.STUDY, 2000);
            seedCompleted(other, MetacogDomain.STUDY, 2000);

            long started = System.nanoTime();
            MetacogDeviationsResponse response = service.getMetacogDeviations(owner, MetacogDomain.STUDY, null, null, null, null);
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

            MetacogDeviationsResponse.DomainSeries study = response.domains().get(0);
            assertThat(study.completedCount()).isEqualTo(2000);
            // 기본 페이지 크기 50, 0번 페이지(가장 최근 50건)만 응답한다
            assertThat(study.points()).hasSize(50);
            assertThat(study.page().totalElements()).isEqualTo(2000);
            assertThat(study.page().totalPages()).isEqualTo(40);
            System.out.println("[PERF] deviations(2000 rows, 1 domain) = " + elapsedMs + " ms");
            assertThat(elapsedMs).isLessThan(1000L);
        }

        @Test
        @DisplayName("전체 영역 조회도 2,000건에서 정확하다")
        void allDomainsCount() {
            seedCompleted(owner, MetacogDomain.STUDY, 1000);
            seedCompleted(owner, MetacogDomain.WORK, 1000);

            long started = System.nanoTime();
            MetacogDeviationsResponse response = service.getMetacogDeviations(owner, null, null, null, null, null);
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

            int total = response.domains().stream().mapToInt(MetacogDeviationsResponse.DomainSeries::completedCount).sum();
            assertThat(response.domains()).hasSize(MetacogDomain.values().length);
            assertThat(total).isEqualTo(2000);
            System.out.println("[PERF] deviations(2000 rows, all domains) = " + elapsedMs + " ms");
            assertThat(elapsedMs).isLessThan(1000L);
        }

        @Test
        @DisplayName("500건 이력에서 최근 5회 창의 패턴을 정확히 계산한다")
        void patternsOnLargeHistory() {
            // seedCompleted: 실제 점수 = 80 + (i % 5) → 점수 편차 = i % 5 (0,1,2,3,4 반복), 시간·만족도 편차 0
            // 마지막 5회 i = 495..499 → 편차 0,1,2,3,4 → 양수(과소 예측) 4회
            seedCompleted(owner, MetacogDomain.STUDY, 500);

            MetacogDeviationsResponse.DomainSeries study =
                    service.getMetacogDeviations(owner, MetacogDomain.STUDY, null, null, null, null).domains().get(0);

            assertThat(study.completedCount()).isEqualTo(500);
            assertThat(study.patterns()).hasSize(1);
            MetacogDeviationsResponse.Pattern p = study.patterns().get(0);
            assertThat(p.metric().name()).isEqualTo("SCORE");
            assertThat(p.direction().name()).isEqualTo("UNDER_PREDICTED");
            assertThat(p.count()).isEqualTo(4);
            assertThat(p.windowSize()).isEqualTo(5);
        }
    }
}
