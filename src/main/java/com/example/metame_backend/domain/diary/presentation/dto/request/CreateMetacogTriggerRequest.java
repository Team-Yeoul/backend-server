package com.example.metame_backend.domain.diary.presentation.dto.request;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateMetacogTriggerRequest(
        @NotNull(message = "record_id(연결할 일일 기록 ID)는 필수입니다.")
        UUID recordId,

        @NotNull(message = "domain(영역)은 필수입니다. STUDY, WORK, HOBBY, RELATION 중 하나를 보내 주세요.")
        MetacogDomain domain,

        @NotNull(message = "predicted_score(예상 점수)는 필수입니다.")
        @DecimalMin(value = "0.0", message = "predicted_score(예상 점수)는 0 이상이어야 합니다.")
        @DecimalMax(value = "100.0", message = "predicted_score(예상 점수)는 100 이하여야 합니다.")
        Double predictedScore,

        @NotNull(message = "predicted_time_min(예상 소요 시간)은 필수입니다.")
        @DecimalMin(value = "0.0", message = "predicted_time_min(예상 소요 시간)은 0분 이상이어야 합니다.")
        @DecimalMax(value = "1440.0", message = "predicted_time_min(예상 소요 시간)은 1440분(24시간) 이하여야 합니다.")
        Double predictedTimeMin,

        @NotNull(message = "predicted_satisfaction(예상 만족도)는 필수입니다.")
        @DecimalMin(value = "0.0", message = "predicted_satisfaction(예상 만족도)는 0 이상이어야 합니다.")
        @DecimalMax(value = "100.0", message = "predicted_satisfaction(예상 만족도)는 100 이하여야 합니다.")
        Double predictedSatisfaction
) {}
