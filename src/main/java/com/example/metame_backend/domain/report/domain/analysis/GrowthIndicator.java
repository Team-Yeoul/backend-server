package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class GrowthIndicator {

    private final double previousAccuracy;
    private final double currentAccuracy;
    private final double growthRate;

    public static GrowthIndicator of(double previousAccuracy, double currentAccuracy) {
        double rate = previousAccuracy > 0 ? ((currentAccuracy - previousAccuracy) / previousAccuracy) * 100.0 : 0.0;
        return GrowthIndicator.builder()
                .previousAccuracy(previousAccuracy)
                .currentAccuracy(currentAccuracy)
                .growthRate(rate)
                .build();
    }

    public boolean isPositiveGrowth() {
        return growthRate > 0;
    }
}
