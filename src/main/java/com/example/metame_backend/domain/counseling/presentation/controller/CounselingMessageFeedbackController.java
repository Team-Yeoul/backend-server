package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.MessageFeedbackUseCase;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import com.example.metame_backend.domain.counseling.presentation.dto.request.MessageFeedbackRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageFeedbackResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/counseling-sessions/{sessionId}/messages/{messageId}/feedback")
@RequiredArgsConstructor
public class CounselingMessageFeedbackController {

    private final MessageFeedbackUseCase feedbacks;

    @PutMapping
    public ResponseEntity<MessageFeedbackResponse> save(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @Valid @RequestBody MessageFeedbackRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        MessageFeedback saved = feedbacks.save(userDetails.getUserId(), sessionId, messageId,
                request.rating(), request.reasonTags(), request.text());
        return ResponseEntity.ok(MessageFeedbackResponse.of(saved));
    }

    @GetMapping
    public ResponseEntity<MessageFeedbackResponse> find(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return feedbacks.find(userDetails.getUserId(), sessionId, messageId)
                .map(feedback -> ResponseEntity.ok(MessageFeedbackResponse.of(feedback)))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "피드백이 없습니다."));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        feedbacks.delete(userDetails.getUserId(), sessionId, messageId);
        return ResponseEntity.noContent().build();
    }
}
