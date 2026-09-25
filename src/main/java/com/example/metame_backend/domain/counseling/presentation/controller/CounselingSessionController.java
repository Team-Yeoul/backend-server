package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.domain.counseling.application.port.in.CreateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.presentation.dto.request.CreateSessionRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SessionResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/counseling-sessions")
@RequiredArgsConstructor
public class CounselingSessionController {

    private final CreateChatSessionUseCase createSessionUseCase;
    private final GetChatSessionUseCase getSessionUseCase;

    @PostMapping
    public ResponseEntity<SessionResponse> createSession(
            @Valid @RequestBody CreateSessionRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSession session = createSessionUseCase.createSession(userDetails.getUserId(), request.title());
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionResponse.of(session));
    }

    @GetMapping
    public ResponseEntity<List<SessionResponse>> listSessions(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<SessionResponse> sessions = getSessionUseCase.listUserSessions(userDetails.getUserId()).stream()
                .map(SessionResponse::of)
                .toList();
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionResponse> getSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSession session = getSessionUseCase.getSession(sessionId);
        return ResponseEntity.ok(SessionResponse.of(session));
    }
}
