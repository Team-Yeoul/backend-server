package com.example.metame_backend.domain.diary.presentation.dto.request;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateMetacogTriggerRequest(
        @NotNull
        UUID recordId,

        @NotNull
        MetacogDomain domain,

        @NotNull @DecimalMin("0.0") @DecimalMax("100.0")
        Double predictedScore,

        @NotNull @DecimalMin("0.0") @DecimalMax("1440.0")
        Double predictedTimeMin,

        @NotNull @DecimalMin("0.0") @DecimalMax("100.0")
        Double predictedSatisfaction
) {}
