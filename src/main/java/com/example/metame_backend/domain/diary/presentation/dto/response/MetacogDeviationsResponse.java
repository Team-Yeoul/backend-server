package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.DeviationDirection;
import com.example.metame_backend.domain.diary.domain.MetacogDeviation;
import com.example.metame_backend.domain.diary.domain.MetacogDeviationAnalyzer;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogMetric;
import com.example.metame_backend.domain.diary.domain.MetacogPattern;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogDeviationDto;
import com.example.metame_backend.global.common.KstTime;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * 영역별 편차 누적 조회 응답.
 * - 기간: from~to(양끝 포함, 날짜 단위). 누적 평균과 패턴은 기간 안에서만 계산한다.
 * - 페이지: 0번이 가장 최근 페이지이며, 각 페이지 안의 points는 시간 오름차순이다.
 */
public record MetacogDeviationsResponse(
        LocalDate from,
        LocalDate to,
        List<DomainSeries> domains
) {

    public record DomainSeries(
            MetacogDomain domain,
            int completedCount,
            List<Point> points,
            List<Pattern> patterns,
            PageInfo page
    ) {}

    public record PageInfo(
            int number,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record Point(
            UUID triggerId,
            LocalDateTime createdAt,
            MetacogDeviationDto deviation,
            MetacogDeviationDto cumulativeAverage
    ) {}

    public record Pattern(
            MetacogMetric metric,
            DeviationDirection direction,
            int count,
            int windowSize,
            String message
    ) {}

    /**
     * @param completedOldestFirst 기간 안의 해당 영역 완료 트리거 (생성 시각, 트리거 ID 오름차순)
     * @param page                 0부터 시작하는 페이지 번호. 0이 가장 최근 페이지
     * @param size                 페이지 크기 (1 이상)
     */
    public static DomainSeries seriesOf(MetacogDomain domain, List<MetacogTrigger> completedOldestFirst,
                                        int page, int size) {
        // 누적 평균은 기간 시작부터 계산해야 하므로 페이지를 자르기 전에 전체 시계열을 만든다.
        List<MetacogDeviation> deviations = completedOldestFirst.stream()
                .map(MetacogDeviation::of)
                .toList();
        List<MetacogDeviation> cumulative = MetacogDeviationAnalyzer.cumulativeAverages(deviations);

        int total = completedOldestFirst.size();
        long end = total - (long) page * size;            // 이 페이지의 끝(배타)
        long start = Math.max(0L, end - size);           // 이 페이지의 시작(포함)
        List<Point> points = end <= 0
                ? List.of()
                : IntStream.range((int) start, (int) end)
                    .mapToObj(i -> new Point(
                            completedOldestFirst.get(i).getTriggerId(),
                            KstTime.toKst(completedOldestFirst.get(i).getCreatedAt()),
                            MetacogDeviationDto.from(deviations.get(i)),
                            MetacogDeviationDto.from(cumulative.get(i))))
                    .toList();

        List<Pattern> patterns = MetacogDeviationAnalyzer.detectPatterns(deviations).stream()
                .map(p -> new Pattern(p.metric(), p.direction(), p.count(), p.windowSize(), messageOf(domain, p)))
                .toList();

        int totalPages = (int) ((total + (long) size - 1) / size);
        return new DomainSeries(domain, total, points, patterns,
                new PageInfo(page, size, total, totalPages));
    }

    private static String messageOf(MetacogDomain domain, MetacogPattern pattern) {
        return String.format("[%s] %s %s 패턴: 최근 %d회 중 %d회",
                domainLabel(domain),
                metricLabel(pattern.metric()),
                pattern.direction() == DeviationDirection.OVER_PREDICTED ? "과대 예측" : "과소 예측",
                pattern.windowSize(),
                pattern.count());
    }

    private static String domainLabel(MetacogDomain domain) {
        return switch (domain) {
            case STUDY -> "학업";
            case WORK -> "직장";
            case HOBBY -> "취미";
            case RELATION -> "관계";
        };
    }

    private static String metricLabel(MetacogMetric metric) {
        return switch (metric) {
            case SCORE -> "점수";
            case TIME -> "소요 시간";
            case SATISFACTION -> "만족도";
        };
    }
}
