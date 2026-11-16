package com.example.metame_backend.domain.diary.presentation.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record SubmitMetacogTriggerResultRequest(
        @NotNull(message = "actual_score(실제 점수)는 필수입니다.")
        @DecimalMin(value = "0.0", message = "actual_score(실제 점수)는 0 이상이어야 합니다.")
        @DecimalMax(value = "100.0", message = "actual_score(실제 점수)는 100 이하여야 합니다.")
        Double actualScore,

        @NotNull(message = "actual_time_min(실제 소요 시간)은 필수입니다.")
        @DecimalMin(value = "0.0", message = "actual_time_min(실제 소요 시간)은 0분 이상이어야 합니다.")
        @DecimalMax(value = "1440.0", message = "actual_time_min(실제 소요 시간)은 1440분(24시간) 이하여야 합니다.")
        Double actualTimeMin,

        @NotNull(message = "actual_satisfaction(실제 만족도)는 필수입니다.")
        @DecimalMin(value = "0.0", message = "actual_satisfaction(실제 만족도)는 0 이상이어야 합니다.")
        @DecimalMax(value = "100.0", message = "actual_satisfaction(실제 만족도)는 100 이하여야 합니다.")
        Double actualSatisfaction
) {}
