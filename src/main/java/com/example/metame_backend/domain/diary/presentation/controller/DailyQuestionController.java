package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.diary.application.port.in.DailyQuestionUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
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
@RequestMapping("/v1/daily-questions")
@RequiredArgsConstructor
public class DailyQuestionController {

    private final DailyQuestionUseCase dailyQuestionUseCase;

    @GetMapping("/today")
    public ResponseEntity<TodayQuestionResponse> getTodayQuestion(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(dailyQuestionUseCase.getTodayQuestion(userDetails.getUserId()));
    }

    @PostMapping("/{questionId}/tail-questions")
    public ResponseEntity<TailQuestionResponse> createTailQuestion(
            @PathVariable UUID questionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        TailQuestionResponse response = dailyQuestionUseCase.createTailQuestion(userDetails.getUserId(), questionId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{questionId}/tail-questions/{tailId}")
    public ResponseEntity<TailQuestionResponse> updateTailQuestionAnswer(
            @PathVariable UUID questionId,
            @PathVariable UUID tailId,
            @Valid @RequestBody UpdateTailAnswerRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        TailQuestionResponse response = dailyQuestionUseCase.updateTailQuestionAnswer(
                userDetails.getUserId(), questionId, tailId, request);
        return ResponseEntity.ok(response);
    }
}
