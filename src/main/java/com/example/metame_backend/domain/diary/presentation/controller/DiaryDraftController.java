package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.diary.application.service.DiaryDraftService;
import com.example.metame_backend.domain.diary.domain.DiaryDraft;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/daily-records/draft")
@RequiredArgsConstructor
public class DiaryDraftController {
    private final DiaryDraftService service;
    public record SaveRequest(@Valid @NotNull CreateDailyRecordRequest content,
                              @NotNull @Min(0) @Max(9007199254740990L) Long revision) {}
    public record RevisionRequest(@NotNull @Min(1) @Max(9007199254740990L) Long revision) {}

    @GetMapping
    public DiaryDraft get(@AuthenticationPrincipal CustomUserDetails user) { return service.get(user.getUserId()); }
    @PutMapping
    public DiaryDraft save(@AuthenticationPrincipal CustomUserDetails user, @Valid @RequestBody SaveRequest request) {
        return service.save(user.getUserId(), request.content(), request.revision());
    }
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CustomUserDetails user, @RequestParam long revision) {
        service.delete(user.getUserId(), revision);
    }
    @PostMapping("/publish")
    @ResponseStatus(HttpStatus.CREATED)
    public DailyRecordDetailResponse publish(@AuthenticationPrincipal CustomUserDetails user,
                                            @Valid @RequestBody RevisionRequest request) {
        return service.publish(user.getUserId(), request.revision());
    }
}
