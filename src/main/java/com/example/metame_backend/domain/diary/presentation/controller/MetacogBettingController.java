package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogBettingUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogBettingRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogBettingResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogBettingResponse;
import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/metacog-bettings")
@SensitiveConsentRequired
@RequiredArgsConstructor
public class MetacogBettingController {

    private final MetacogBettingUseCase metacogBettingUseCase;

    @PostMapping
    public ResponseEntity<MetacogBettingResponse> createMetacogBetting(
            @Valid @RequestBody CreateMetacogBettingRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogBettingResponse response = metacogBettingUseCase.createMetacogBetting(
                userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{bettingId}/result")
    public ResponseEntity<MetacogBettingResponse> submitMetacogBettingResult(
            @PathVariable UUID bettingId,
            @Valid @RequestBody SubmitMetacogBettingResultRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogBettingResponse response = metacogBettingUseCase.submitMetacogBettingResult(
                userDetails.getUserId(), bettingId, request);
        return ResponseEntity.ok(response);
    }
}
