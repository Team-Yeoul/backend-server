package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerDetailResponse;

import java.util.UUID;

public interface MetacogTriggerUseCase {

    MetacogTriggerDetailResponse createMetacogTrigger(UUID userId, CreateMetacogTriggerRequest request);

    MetacogTriggerDetailResponse submitMetacogTriggerResult(UUID userId, UUID triggerId,
                                                              SubmitMetacogTriggerResultRequest request);

    MetacogTriggerDetailResponse getMetacogTriggerReport(UUID userId, UUID triggerId);
}
