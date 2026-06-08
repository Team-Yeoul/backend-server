package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;

import java.util.UUID;

public interface DailyRecordUseCase {

    DailyRecordDetailResponse createDailyRecord(UUID userId, CreateDailyRecordRequest request);

    DailyRecordListResponse listDailyRecords(UUID userId, int page, int size, java.time.LocalDate startDate, java.time.LocalDate endDate);

    DailyRecordDetailResponse getDailyRecord(UUID userId, UUID recordId);

    DailyRecordDetailResponse updateDailyRecord(UUID userId, UUID recordId, UpdateDailyRecordRequest request);

    void deleteDailyRecord(UUID userId, UUID recordId);
}
