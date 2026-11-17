package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryCorrectionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryCorrectionUseCase.InsightView;
import com.example.metame_backend.domain.counseling.presentation.dto.request.CorrectInsightRequest;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** AI가 나를 어떻게 기억하는지 보고 고치는 화면의 API (명세 §35). */
@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/memory/insights")
@RequiredArgsConstructor
public class MemoryController {

    private final MemoryCorrectionUseCase memory;

    @GetMapping
    public ResponseEntity<List<InsightView>> list(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(memory.listInsights(userDetails.getUserId()));
    }

    @PostMapping("/{insightId}/confirm")
    public ResponseEntity<InsightView> confirm(@PathVariable UUID insightId,
                                               @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(memory.confirm(userDetails.getUserId(), insightId));
    }

    @PutMapping("/{insightId}")
    public ResponseEntity<InsightView> correct(@PathVariable UUID insightId,
                                               @Valid @RequestBody CorrectInsightRequest request,
                                               @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(memory.correct(userDetails.getUserId(), insightId, request.content()));
    }

    @PostMapping("/{insightId}/retract")
    public ResponseEntity<Void> retract(@PathVariable UUID insightId,
                                        @AuthenticationPrincipal CustomUserDetails userDetails) {
        memory.retract(userDetails.getUserId(), insightId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{insightId}")
    public ResponseEntity<Void> delete(@PathVariable UUID insightId,
                                       @AuthenticationPrincipal CustomUserDetails userDetails) {
        memory.delete(userDetails.getUserId(), insightId);
        return ResponseEntity.noContent().build();
    }
}
