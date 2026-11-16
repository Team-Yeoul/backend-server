package com.example.metame_backend.domain.diary.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * 영역별 편차 누적 분석 규칙.
 * - 패턴: 최근 WINDOW_SIZE회 중 같은 방향 편차가 MIN_REPEAT_COUNT회 이상이면 패턴 (기획서 "편차 3회 이상 반복", "최근 5회 기준")
 * - 편차 0은 어느 방향에도 세지 않는다.
 * - 누적 평균은 시작부터 해당 시점까지의 부호 있는 편차 평균이다.
 */
public final class MetacogDeviationAnalyzer {

    public static final int WINDOW_SIZE = 5;
    public static final int MIN_REPEAT_COUNT = 3;

    /** 조회 기간 기본값(오늘 포함 N일)과 최대 길이 */
    public static final int DEFAULT_PERIOD_DAYS = 90;
    public static final int MAX_PERIOD_DAYS = 365;

    /** 영역별 누적 그래프 페이지 크기 기본값과 최대값 */
    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 200;

    private MetacogDeviationAnalyzer() {}

    /**
     * @param deviationsOldestFirst 생성 순서(오래된 것 먼저)로 정렬된 편차 목록
     */
    public static List<MetacogDeviation> cumulativeAverages(List<MetacogDeviation> deviationsOldestFirst) {
        List<MetacogDeviation> result = new ArrayList<>(deviationsOldestFirst.size());
        double sumScore = 0.0;
        double sumTime = 0.0;
        double sumSatisfaction = 0.0;
        int n = 0;
        for (MetacogDeviation d : deviationsOldestFirst) {
            n++;
            sumScore += d.scorePts();
            sumTime += d.timePct();
            sumSatisfaction += d.satisfactionPts();
            result.add(new MetacogDeviation(sumScore / n, sumTime / n, sumSatisfaction / n));
        }
        return result;
    }

    /**
     * @param deviationsOldestFirst 생성 순서(오래된 것 먼저)로 정렬된 편차 목록
     */
    public static List<MetacogPattern> detectPatterns(List<MetacogDeviation> deviationsOldestFirst) {
        int from = Math.max(0, deviationsOldestFirst.size() - WINDOW_SIZE);
        List<MetacogDeviation> window = deviationsOldestFirst.subList(from, deviationsOldestFirst.size());
        int windowSize = window.size();

        List<MetacogPattern> patterns = new ArrayList<>();
        for (MetacogMetric metric : MetacogMetric.values()) {
            int overCount = 0;
            int underCount = 0;
            for (MetacogDeviation d : window) {
                double v = d.valueOf(metric);
                if (v < 0) overCount++;
                else if (v > 0) underCount++;
            }
            if (overCount >= MIN_REPEAT_COUNT) {
                patterns.add(new MetacogPattern(metric, DeviationDirection.OVER_PREDICTED, overCount, windowSize));
            }
            if (underCount >= MIN_REPEAT_COUNT) {
                patterns.add(new MetacogPattern(metric, DeviationDirection.UNDER_PREDICTED, underCount, windowSize));
            }
        }
        return patterns;
    }
}
