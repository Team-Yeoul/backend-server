package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;
import com.example.metame_backend.global.dto.MessageResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/daily-records")
@RequiredArgsConstructor
public class DailyRecordController {

    private final DailyRecordUseCase dailyRecordUseCase;

    @PostMapping
    public ResponseEntity<DailyRecordDetailResponse> createDailyRecord(
            @Valid @RequestBody CreateDailyRecordRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        DailyRecordDetailResponse response = dailyRecordUseCase.createDailyRecord(userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<DailyRecordListResponse> listDailyRecords(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "start_date", required = false) LocalDate startDate,
            @RequestParam(name = "end_date", required = false) LocalDate endDate,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        DailyRecordListResponse response = dailyRecordUseCase.listDailyRecords(
                userDetails.getUserId(), page, size, startDate, endDate);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{recordId}")
    public ResponseEntity<DailyRecordDetailResponse> getDailyRecord(
            @PathVariable UUID recordId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        DailyRecordDetailResponse response = dailyRecordUseCase.getDailyRecord(userDetails.getUserId(), recordId);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{recordId}")
    public ResponseEntity<DailyRecordDetailResponse> updateDailyRecord(
            @PathVariable UUID recordId,
            @Valid @RequestBody UpdateDailyRecordRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        DailyRecordDetailResponse response = dailyRecordUseCase.updateDailyRecord(
                userDetails.getUserId(), recordId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{recordId}")
    public ResponseEntity<MessageResponse> deleteDailyRecord(
            @PathVariable UUID recordId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        dailyRecordUseCase.deleteDailyRecord(userDetails.getUserId(), recordId);
        return ResponseEntity.ok(MessageResponse.success());
    }
}
