package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.CreateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.UpdateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.presentation.dto.request.CreateSessionRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.UpdateSessionRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SessionListResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SessionResponse;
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
@RequestMapping("/v1/counseling-sessions")
@RequiredArgsConstructor
public class CounselingSessionController {

    private final CreateChatSessionUseCase createSessionUseCase;
    private final GetChatSessionUseCase getSessionUseCase;
    private final UpdateChatSessionUseCase updateSessionUseCase;

    @PostMapping
    public ResponseEntity<SessionResponse> createSession(
            @Valid @RequestBody CreateSessionRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSession session = createSessionUseCase.createSession(userDetails.getUserId(), request.title());
        return ResponseEntity.ok().body(SessionResponse.of(session));
    }

    @GetMapping
    public ResponseEntity<SessionListResponse> listSessions(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var sessions = getSessionUseCase.listUserSessions(userDetails.getUserId()).stream()
                .map(SessionResponse::of)
                .toList();
        return ResponseEntity.ok(SessionListResponse.of(sessions));
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionResponse> getSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSession session = getSessionUseCase.getSession(userDetails.getUserId(), sessionId);
        return ResponseEntity.ok(SessionResponse.of(session));
    }

    @PutMapping("/{sessionId}")
    public ResponseEntity<Void> updateSession(
            @PathVariable UUID sessionId,
            @Valid @RequestBody UpdateSessionRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        updateSessionUseCase.updateSession(userDetails.getUserId(), sessionId, request.title());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        updateSessionUseCase.deleteSession(userDetails.getUserId(), sessionId);
        return ResponseEntity.noContent().build();
    }
}
