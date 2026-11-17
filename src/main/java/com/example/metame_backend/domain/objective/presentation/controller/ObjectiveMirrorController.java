package com.example.metame_backend.domain.objective.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.objective.application.port.in.ObjectiveMirrorUseCase;
import com.example.metame_backend.domain.objective.presentation.dto.request.CreateObjectiveMirrorRequest;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorListResponse;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/objective-mirrors")
@RequiredArgsConstructor
public class ObjectiveMirrorController {

    private final ObjectiveMirrorUseCase objectiveMirrorUseCase;

    @PostMapping
    public ResponseEntity<ObjectiveMirrorResponse> createObjectiveMirror(
            @Valid @RequestBody CreateObjectiveMirrorRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ObjectiveMirrorResponse response =
                objectiveMirrorUseCase.createObjectiveMirror(userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{mirrorId}")
    public ResponseEntity<ObjectiveMirrorResponse> getObjectiveMirror(
            @PathVariable UUID mirrorId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(objectiveMirrorUseCase.getObjectiveMirror(userDetails.getUserId(), mirrorId));
    }

    @GetMapping
    public ResponseEntity<ObjectiveMirrorListResponse> listObjectiveMirrors(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(objectiveMirrorUseCase.listObjectiveMirrors(userDetails.getUserId(), page, size));
    }
}
