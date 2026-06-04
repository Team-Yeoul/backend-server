package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogBettingRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogBettingResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogBettingResponse;

import java.util.UUID;

public interface MetacogBettingUseCase {

    MetacogBettingResponse createMetacogBetting(UUID userId, CreateMetacogBettingRequest request);

    MetacogBettingResponse submitMetacogBettingResult(UUID userId, UUID bettingId,
                                                       SubmitMetacogBettingResultRequest request);
}
