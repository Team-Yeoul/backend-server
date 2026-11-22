package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase.SensitiveInfoChange;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateConsentsRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateSensitiveInfoRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.ConsentsResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users/me/consents")
@RequiredArgsConstructor
public class ConsentController {

    private final ConsentUseCase consentUseCase;

    @GetMapping
    public ResponseEntity<ConsentsResponse> getMyConsents(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(consentUseCase.getMyConsents(userDetails.getUserId()));
    }

    @PutMapping
    public ResponseEntity<ConsentsResponse> updateMyConsents(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UpdateConsentsRequest request) {
        return ResponseEntity.ok(consentUseCase.updateMyConsents(userDetails.getUserId(), request.consents()));
    }

    @PutMapping("/sensitive-info")
    public ResponseEntity<ConsentsResponse> updateSensitiveInfo(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UpdateSensitiveInfoRequest request) {
        SensitiveInfoChange change = new SensitiveInfoChange(
                request.agreed(),
                request.version(),
                request.deletionMode(),
                Boolean.TRUE.equals(request.delayedDeletionConsent()));
        return ResponseEntity.ok(consentUseCase.updateSensitiveInfo(userDetails.getUserId(), change));
    }
}
