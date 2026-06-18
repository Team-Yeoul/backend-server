package com.example.metame_backend.domain.report.presentation.controller;

import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.request.CreateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportDetailResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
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
@RequestMapping("/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportUseCase reportUseCase;

    @PostMapping
    public ResponseEntity<ReportDetailResponse> createReport(
            @Valid @RequestBody CreateReportRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ReportDetailResponse response = reportUseCase.createReport(userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/generate")
    public ResponseEntity<ReportDetailResponse> generateReport(
            @RequestBody(required = false) GenerateReportRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        GenerateReportRequest safeRequest = request != null ? request : new GenerateReportRequest(null, null, null);
        ReportDetailResponse response = reportUseCase.generateReport(userDetails.getUserId(), safeRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<ReportListResponse> listReports(
            @RequestParam(required = false) ReportType reportType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ReportListResponse response = reportUseCase.listReports(
                userDetails.getUserId(), reportType, page, size, startDate, endDate);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{reportId}")
    public ResponseEntity<ReportDetailResponse> getReport(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ReportDetailResponse response = reportUseCase.getReport(userDetails.getUserId(), reportId);
        return ResponseEntity.ok(response);
    }
}
