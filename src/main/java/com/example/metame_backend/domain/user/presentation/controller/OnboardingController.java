package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/onboarding")
@RequiredArgsConstructor
public class OnboardingController {

    private final OnboardingUseCase onboardingUseCase;

    @PostMapping
    public ResponseEntity<OnboardingResultResponse> submitOnboarding(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody OnboardingRequest request) {
        return ResponseEntity.ok(onboardingUseCase.submitOnboarding(userDetails.getUserId(), request));
    }

    @GetMapping("/result")
    public ResponseEntity<OnboardingResultResponse> getOnboardingResult(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(onboardingUseCase.getOnboardingResult(userDetails.getUserId()));
    }
}
