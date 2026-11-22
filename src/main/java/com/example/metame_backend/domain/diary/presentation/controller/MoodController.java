package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MoodUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.request.MoodRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MoodRecordResponse;
import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 기분은 감정 정보라 민감정보 동의 범위에 든다. 쓰기와 조회 모두 동의를 확인한다.
 */
@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/moods")
@RequiredArgsConstructor
public class MoodController {

    private final MoodUseCase moodUseCase;

    @PutMapping("/{date}")
    public ResponseEntity<MoodRecordResponse> recordMood(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody MoodRecordRequest request) {
        return ResponseEntity.ok(MoodRecordResponse.from(
                moodUseCase.recordMood(userDetails.getUserId(), date, request.mood())));
    }

    @GetMapping
    @SensitiveConsentRequired(reads = true)
    public ResponseEntity<MoodRecordResponse.ListResponse> getMoods(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(MoodRecordResponse.ListResponse.of(
                moodUseCase.getMoods(userDetails.getUserId(), from, to)));
    }
}
