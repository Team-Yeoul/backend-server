package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.ChatSideThreadUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.presentation.dto.request.AnchorMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.ThreadMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageListResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SendMessageResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SideThreadResponse;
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
@RequestMapping("/v1/counseling-sessions/{sessionId}")
@RequiredArgsConstructor
public class CounselingSideThreadController {

    private final ChatSideThreadUseCase sideThreadUseCase;

    @PostMapping("/branches/{branchId}/side-threads")
    public ResponseEntity<SideThreadResponse> createSideThread(
            @PathVariable UUID sessionId,
            @PathVariable UUID branchId,
            @Valid @RequestBody AnchorMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSideThread sideThread = sideThreadUseCase.createSideThread(
                userDetails.getUserId(), sessionId, branchId, request.anchorMessageId());
        return ResponseEntity.status(HttpStatus.CREATED).body(SideThreadResponse.of(sideThread));
    }

    @GetMapping("/side-threads/{sideThreadId}/messages")
    public ResponseEntity<MessageListResponse> listMessages(
            @PathVariable UUID sessionId,
            @PathVariable UUID sideThreadId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var messages = sideThreadUseCase.listMessages(userDetails.getUserId(), sessionId, sideThreadId).stream()
                .map(MessageResponse::of)
                .toList();
        return ResponseEntity.ok(MessageListResponse.of(messages));
    }

    @PostMapping("/side-threads/{sideThreadId}/messages")
    public ResponseEntity<SendMessageResponse> sendMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID sideThreadId,
            @Valid @RequestBody ThreadMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var result = sideThreadUseCase.sendUserMessage(
                userDetails.getUserId(), sessionId, sideThreadId, request.content());
        return ResponseEntity.status(HttpStatus.CREATED).body(SendMessageResponse.of(result));
    }
}
