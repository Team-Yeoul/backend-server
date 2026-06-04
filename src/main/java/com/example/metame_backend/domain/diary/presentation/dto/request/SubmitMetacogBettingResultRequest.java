package com.example.metame_backend.domain.diary.presentation.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record SubmitMetacogBettingResultRequest(
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0")
        Double actualScore,

        @NotNull @DecimalMin("0.0") @DecimalMax("1440.0")
        Double actualTimeMin,

        @NotNull @DecimalMin("0.0") @DecimalMax("100.0")
        Double actualSatisfaction
) {}
