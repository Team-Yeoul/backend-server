package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerDetailResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/metacog-triggers")
@RequiredArgsConstructor
public class MetacogTriggerController {

    private final MetacogTriggerUseCase metacogTriggerUseCase;

    @PostMapping
    public ResponseEntity<MetacogTriggerDetailResponse> createMetacogTrigger(
            @Valid @RequestBody CreateMetacogTriggerRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerDetailResponse response = metacogTriggerUseCase.createMetacogTrigger(
                userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{triggerId}/result")
    public ResponseEntity<MetacogTriggerDetailResponse> submitMetacogTriggerResult(
            @PathVariable UUID triggerId,
            @Valid @RequestBody SubmitMetacogTriggerResultRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerDetailResponse response = metacogTriggerUseCase.submitMetacogTriggerResult(
                userDetails.getUserId(), triggerId, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{triggerId}/report")
    public ResponseEntity<MetacogTriggerDetailResponse> getMetacogTriggerReport(
            @PathVariable UUID triggerId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MetacogTriggerDetailResponse response = metacogTriggerUseCase.getMetacogTriggerReport(
                userDetails.getUserId(), triggerId);
        return ResponseEntity.ok(response);
    }
}
