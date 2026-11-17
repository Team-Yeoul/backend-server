package com.example.metame_backend.domain.report.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportResponse;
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
@RequestMapping("/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportUseCase reportUseCase;

    @PostMapping
    public ResponseEntity<ReportResponse> generateReport(
            @Valid @RequestBody GenerateReportRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ReportResponse response = reportUseCase.createReport(userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<ReportListResponse> listReports(
            @RequestParam(name = "report_type", required = false) ReportType reportType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "start_date", required = false) LocalDate startDate,
            @RequestParam(name = "end_date", required = false) LocalDate endDate,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ReportListResponse response = reportUseCase.listReports(
                userDetails.getUserId(), reportType, page, size, startDate, endDate);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{reportId}")
    public ResponseEntity<ReportResponse> getReport(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(reportUseCase.getReport(userDetails.getUserId(), reportId));
    }
}
