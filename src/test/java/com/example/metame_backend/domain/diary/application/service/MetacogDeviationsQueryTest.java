package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse.DomainSeries;
import com.example.metame_backend.domain.diary.support.FakeMetacogTriggerRepository;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.TimeZone;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 영역별 편차 누적 조회의 기간 제한·페이지네이션·입력 검증을 인메모리 저장소로 검증한다. */
@ExtendWith(MockitoExtension.class)
@DisplayName("영역별 편차 누적 조회 — 기간·페이지네이션")
class MetacogDeviationsQueryTest {

    // 오늘 = 2026-11-16 (UTC). 기본 기간 90일 = 2026-08-19 ~ 2026-11-16
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC);

    @Mock private DailyRecordRepositoryPort dailyRecords;
    @Mock private DiaryAIPort diaryAI;

    private FakeMetacogTriggerRepository repo;
    private MetacogTriggerService service;
    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repo = new FakeMetacogTriggerRepository();
        service = new MetacogTriggerService(repo, dailyRecords, diaryAI, CLOCK);
    }

    /** 완료 트리거 1건을 지정한 생성 시각과 실제 점수로 저장한다. 예측 점수는 80. */
    private MetacogTrigger completed(UUID userId, MetacogDomain domain, LocalDateTime createdAt, double actualScore) {
        MetacogTrigger t = repo.save(MetacogTrigger.builder()
                .userId(userId).recordId(UUID.randomUUID()).domain(domain)
                .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0)
                .createdAt(createdAt).build());
        return repo.save(t.submitResult(actualScore, 60.0, 70.0));
    }

    private DomainSeries study(LocalDate from, LocalDate to, Integer page, Integer size) {
        return service.getMetacogDeviations(owner, MetacogDomain.STUDY, from, to, page, size).domains().get(0);
    }

    @Nested
    @DisplayName("기간 제한")
    class Period {

        @Test
        @DisplayName("기본 기간은 오늘 포함 90일이며 경계일(시작일 00:00, 종료일 23:59:59)은 포함, 바깥은 제외한다")
        void defaultPeriodBoundaries() {
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-08-18T23:59:59")), 90); // 제외
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-08-19T00:00:00")), 90); // 포함(시작)
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-16T23:59:59")), 90); // 포함(종료일 끝)
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-17T00:00:00")), 90); // 제외

            MetacogDeviationsResponse response = service.getMetacogDeviations(owner, MetacogDomain.STUDY,
                    null, null, null, null);

            assertThat(response.from()).isEqualTo(LocalDate.parse("2026-08-19"));
            assertThat(response.to()).isEqualTo(LocalDate.parse("2026-11-16"));
            assertThat(response.domains().get(0).completedCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("오늘은 KST 날짜로 계산한다: UTC로 2026-11-16 15:30(=KST 11-17 00:30)이면 기본 종료일은 11-17")
        void todayIsKstDate() {
            Clock lateUtc = Clock.fixed(Instant.parse("2026-11-16T15:30:00Z"), ZoneOffset.UTC);
            MetacogTriggerService kstService = new MetacogTriggerService(repo, dailyRecords, diaryAI, lateUtc);
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-17T00:10:00")), 90); // 포함
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-18T00:00:00")), 90); // 제외

            MetacogDeviationsResponse response = kstService.getMetacogDeviations(owner, MetacogDomain.STUDY,
                    null, null, null, null);

            assertThat(response.to()).isEqualTo(LocalDate.parse("2026-11-17"));
            assertThat(response.domains().get(0).completedCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("JVM 시간대가 LA여도 KST 날짜 경계는 같다(저장·조회 모두 시간대 변환)")
        void boundariesHoldUnderOtherJvmZone() {
            TimeZone original = TimeZone.getDefault();
            try {
                TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
                completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-01-01T00:00:00")), 90); // 포함
                completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2025-12-31T23:59:59")), 90); // 제외
                completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-01-01T23:59:59")), 90); // 포함

                DomainSeries s = study(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-01"), null, null);

                assertThat(s.completedCount()).isEqualTo(2);
            } finally {
                TimeZone.setDefault(original);
            }
        }

        @Test
        @DisplayName("명시한 기간은 종료일 하루 전체를 포함한다")
        void explicitRangeIncludesWholeEndDay() {
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-01-01T00:00:00")), 90);
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-01-01T23:59:59.999")), 90);
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-01-02T00:00:00")), 90); // 제외
            completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2025-12-31T23:59:59")), 90); // 제외

            DomainSeries s = study(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-01"), null, null);

            assertThat(s.completedCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("from이 to보다 늦으면 400이다")
        void fromAfterTo_rejected() {
            assertInvalid(() -> study(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-01-01"), null, null),
                    ErrorCode.METACOG_PERIOD_INVALID);
        }

        @Test
        @DisplayName("기간이 정확히 365일이면 허용하고 366일이면 400이다")
        void maxPeriodBoundary() {
            // 2026-01-01 ~ 2026-12-31 = 365일
            assertThat(study(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"), null, null)
                    .completedCount()).isZero();
            // 2026-01-01 ~ 2027-01-01 = 366일
            assertInvalid(() -> study(LocalDate.parse("2026-01-01"), LocalDate.parse("2027-01-01"), null, null),
                    ErrorCode.METACOG_PERIOD_TOO_LONG);
        }

        @Test
        @DisplayName("from만 주면 to는 오늘이고, to만 주면 from은 to 기준 90일 전이다")
        void partialDefaults() {
            MetacogDeviationsResponse fromOnly = service.getMetacogDeviations(owner, MetacogDomain.STUDY,
                    LocalDate.parse("2026-11-10"), null, null, null);
            MetacogDeviationsResponse toOnly = service.getMetacogDeviations(owner, MetacogDomain.STUDY,
                    null, LocalDate.parse("2026-11-16"), null, null);

            assertThat(fromOnly.to()).isEqualTo(LocalDate.parse("2026-11-16"));
            assertThat(toOnly.from()).isEqualTo(LocalDate.parse("2026-08-19"));
        }
    }

    @Nested
    @DisplayName("페이지네이션")
    class Paging {

        private void seedFive() {
            // 시간 오름차순 5건, 점수 편차 +10, +10, -10, +10, -10
            double[] scores = {90, 90, 70, 90, 70};
            for (int i = 0; i < scores.length; i++) {
                completed(owner, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-0" + (i + 1) + "T10:00:00")), scores[i]);
            }
        }

        @Test
        @DisplayName("0번 페이지는 가장 최근 항목이고, 페이지 안에서는 시간 오름차순이다")
        void newestFirstPages_chronologicalWithin() {
            seedFive();

            assertThat(timesOf(study(null, null, 0, 2))).containsExactly("2026-11-04", "2026-11-05");
            assertThat(timesOf(study(null, null, 1, 2))).containsExactly("2026-11-02", "2026-11-03");
            assertThat(timesOf(study(null, null, 2, 2))).containsExactly("2026-11-01");
        }

        @Test
        @DisplayName("범위를 벗어난 페이지는 빈 목록이고 전체 메타데이터는 유지된다")
        void pageBeyondRange_empty() {
            seedFive();

            DomainSeries beyond = study(null, null, 3, 2);

            assertThat(beyond.points()).isEmpty();
            assertThat(beyond.page().totalElements()).isEqualTo(5);
            assertThat(beyond.page().totalPages()).isEqualTo(3);
        }

        @Test
        @DisplayName("같은 생성 시각이어도 모든 페이지를 합치면 중복 없이 전부 한 번씩 나온다")
        void tiedTimestamps_pagesCoverEachOnce() {
            LocalDateTime same = KstTime.storedFromKst(LocalDateTime.parse("2026-11-10T09:00:00"));
            Set<UUID> expected = new HashSet<>();
            for (int i = 0; i < 7; i++) {
                expected.add(completed(owner, MetacogDomain.STUDY, same, 80 + i).getTriggerId());
            }

            Set<UUID> seen = new HashSet<>();
            List<UUID> all = new ArrayList<>();
            for (int page = 0; page < 3; page++) {
                for (MetacogDeviationsResponse.Point p : study(null, null, page, 3).points()) {
                    all.add(p.triggerId());
                    seen.add(p.triggerId());
                }
            }

            assertThat(all).hasSize(7);
            assertThat(seen).isEqualTo(expected);
        }

        @Test
        @DisplayName("누적 평균은 페이지와 무관하게 기간 전체 기준으로 계산된다")
        void cumulativeIsOverWholePeriod() {
            seedFive();

            // 누적 평균 at 11-05 = (10+10-10+10-10)/5 = 2.0 ; at 11-04 = (10+10-10+10)/4 = 5.0
            DomainSeries page0 = study(null, null, 0, 2);
            assertThat(page0.points().get(0).cumulativeAverage().scorePts()).isCloseTo(5.0, org.assertj.core.data.Offset.offset(1e-9));
            assertThat(page0.points().get(1).cumulativeAverage().scorePts()).isCloseTo(2.0, org.assertj.core.data.Offset.offset(1e-9));
        }

        @Test
        @DisplayName("패턴은 페이지와 무관하게 기간의 최근 5회로 계산된다")
        void patternsIndependentOfPage() {
            seedFive();

            DomainSeries page0 = study(null, null, 0, 2);
            DomainSeries page2 = study(null, null, 2, 2);

            assertThat(page0.patterns()).isEqualTo(page2.patterns());
            assertThat(page0.patterns()).hasSize(1);
            assertThat(page0.patterns().get(0).direction().name()).isEqualTo("UNDER_PREDICTED");
            assertThat(page0.patterns().get(0).count()).isEqualTo(3);
        }

        @Test
        @DisplayName("page와 size를 생략하면 0번 페이지, 크기 50이다")
        void defaults() {
            seedFive();

            DomainSeries s = study(null, null, null, null);

            assertThat(s.page().number()).isZero();
            assertThat(s.page().size()).isEqualTo(50);
            assertThat(s.points()).hasSize(5);
            assertThat(s.page().totalPages()).isEqualTo(1);
        }

        @Test
        @DisplayName("항목이 없으면 totalPages는 0이고 points는 비어 있다")
        void emptyPeriod() {
            DomainSeries s = study(null, null, 0, 10);

            assertThat(s.completedCount()).isZero();
            assertThat(s.points()).isEmpty();
            assertThat(s.page().totalPages()).isZero();
            assertThat(s.page().totalElements()).isZero();
        }

        @ParameterizedTest(name = "size={0} 은 허용")
        @CsvSource({"1", "100", "200"})
        void validSizes(int size) {
            seedFive();

            assertThat(study(null, null, 0, size).page().size()).isEqualTo(size);
        }

        @ParameterizedTest(name = "size={0} 은 400")
        @CsvSource({"0", "-1", "201", "100000"})
        void invalidSizes_rejected(int size) {
            assertInvalid(() -> study(null, null, 0, size), ErrorCode.METACOG_PAGE_SIZE_INVALID);
        }

        @Test
        @DisplayName("음수 page는 400이다")
        void negativePage_rejected() {
            assertInvalid(() -> study(null, null, -1, 10), ErrorCode.METACOG_PAGE_INVALID);
        }

        @Test
        @DisplayName("페이지 계산이 큰 page 값에서도 오버플로 없이 빈 목록을 돌려준다")
        void largePage_noOverflow() {
            seedFive();

            DomainSeries s = study(null, null, Integer.MAX_VALUE, 200);

            assertThat(s.points()).isEmpty();
        }

        @Test
        @DisplayName("영역 필터와 페이지를 함께 쓰면 해당 영역만 페이지로 나뉜다")
        void domainFilterWithPaging() {
            seedFive();
            completed(owner, MetacogDomain.WORK, KstTime.storedFromKst(LocalDateTime.parse("2026-11-10T10:00:00")), 80);

            MetacogDeviationsResponse response = service.getMetacogDeviations(owner, MetacogDomain.STUDY,
                    null, null, 0, 10);

            assertThat(response.domains()).hasSize(1);
            assertThat(response.domains().get(0).completedCount()).isEqualTo(5);
        }

        @Test
        @DisplayName("다른 사용자의 트리거는 페이지 메타데이터에도 포함되지 않는다")
        void otherUsersExcludedFromTotals() {
            seedFive();
            completed(other, MetacogDomain.STUDY, KstTime.storedFromKst(LocalDateTime.parse("2026-11-10T10:00:00")), 80);

            assertThat(study(null, null, 0, 50).page().totalElements()).isEqualTo(5);
        }

        private List<String> timesOf(DomainSeries s) {
            return s.points().stream()
                    .map(p -> p.createdAt().toLocalDate().toString())
                    .toList();
        }
    }

    private static void assertInvalid(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode()).isEqualTo(expected));
    }
}
