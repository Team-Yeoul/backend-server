package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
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
@RequestMapping("/v1/metacog-triggers")
@RequiredArgsConstructor
public class MetacogTriggerController {

    private final MetacogTriggerUseCase metacogTriggerUseCase;

    @PostMapping
    public ResponseEntity<MetacogTriggerResponse> createMetacogTrigger(
            @Valid @RequestBody CreateMetacogTriggerRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerResponse response = metacogTriggerUseCase.createMetacogTrigger(
                userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{triggerId}/result")
    public ResponseEntity<MetacogTriggerResponse> submitMetacogTriggerResult(
            @PathVariable UUID triggerId,
            @Valid @RequestBody SubmitMetacogTriggerResultRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerResponse response = metacogTriggerUseCase.submitMetacogTriggerResult(
                userDetails.getUserId(), triggerId, request);
        return ResponseEntity.ok(response);
    }

    // AI로 인사이트를 만드는 조회이므로 GET이라도 민감정보 동의를 확인한다
    @SensitiveConsentRequired(reads = true)
    @GetMapping("/{triggerId}/report")
    public ResponseEntity<MetacogTriggerReportResponse> getMetacogTriggerReport(
            @PathVariable UUID triggerId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerReportResponse response = metacogTriggerUseCase.getMetacogTriggerReport(
                userDetails.getUserId(), triggerId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/deviations")
    public ResponseEntity<MetacogDeviationsResponse> getMetacogDeviations(
            @RequestParam(required = false) MetacogDomain domain,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogDeviationsResponse response = metacogTriggerUseCase.getMetacogDeviations(
                userDetails.getUserId(), domain, from, to, page, size);
        return ResponseEntity.ok(response);
    }
}
