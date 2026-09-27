package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.presentation.dto.request.SendMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageListResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/counseling-sessions/{sessionId}/messages")
@RequiredArgsConstructor
public class CounselingMessageController {

    private final SendChatMessageUseCase sendMessageUseCase;

    @PostMapping
    public ResponseEntity<MessageResponse> sendMessage(
            @PathVariable UUID sessionId,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessage message = sendMessageUseCase.sendMessage(
                sessionId,
                request.branchId(),
                ChatRole.valueOf(request.role()),
                request.content()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(MessageResponse.of(message));
    }

    @GetMapping
    public ResponseEntity<MessageListResponse> listMessages(
            @PathVariable UUID sessionId,
            @RequestParam UUID branchId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var messages = sendMessageUseCase.listBranchMessages(branchId).stream()
                .map(MessageResponse::of)
                .toList();
        return ResponseEntity.ok(MessageListResponse.of(messages));
    }
}
