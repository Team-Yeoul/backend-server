package com.example.metame_backend.domain.diary.presentation.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateMetacogBettingRequest(
        @NotNull
        UUID triggerId,

        @NotNull @Min(1) @Max(100000)
        Integer bettingCoin
) {}
