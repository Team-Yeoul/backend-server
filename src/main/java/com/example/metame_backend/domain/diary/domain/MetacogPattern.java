package com.example.metame_backend.domain.diary.domain;

/**
 * 최근 windowSize회 중 count회 같은 방향의 편차가 반복될 때 정의되는 패턴.
 */
public record MetacogPattern(
        MetacogMetric metric,
        DeviationDirection direction,
        int count,
        int windowSize
) {}
