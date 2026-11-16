package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface MetacogTriggerUseCase {

    MetacogTriggerResponse createMetacogTrigger(UUID userId, CreateMetacogTriggerRequest request);

    MetacogTriggerResponse submitMetacogTriggerResult(UUID userId, UUID triggerId,
                                                      SubmitMetacogTriggerResultRequest request);

    MetacogTriggerReportResponse getMetacogTriggerReport(UUID userId, UUID triggerId);

    /**
     * 영역별 편차 누적 조회. domain이 null이면 전체 영역을 반환한다.
     * from/to가 null이면 최근 90일, page가 null이면 0, size가 null이면 50을 사용한다.
     */
    MetacogDeviationsResponse getMetacogDeviations(UUID userId, MetacogDomain domain,
                                                   LocalDate from, LocalDate to, Integer page, Integer size);
}
