package com.example.metame_backend.domain.counseling.presentation;

import com.example.metame_backend.domain.counseling.application.ChatSessionService;
import com.example.metame_backend.domain.counseling.domain.model.ChatSession;
import com.example.metame_backend.global.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/counseling-sessions")
@RequiredArgsConstructor
public class CounselingSessionController {
    private final ChatSessionService chatSessionService;

    @PostMapping
    public ResponseEntity<CreateSessionResponse> createSession(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody CreateSessionRequest request) {
        ChatSession session = chatSessionService.createSession(userDetails.getUserId(), request.getTitle());
        return ResponseEntity.ok(new CreateSessionResponse(session.getSessionId(), session.getTitle()));
    }

    @GetMapping
    public ResponseEntity<List<SessionListResponse>> getUserSessions(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<ChatSession> sessions = chatSessionService.getUserSessions(userDetails.getUserId());
        List<SessionListResponse> responses = sessions.stream()
                .map(s -> new SessionListResponse(s.getSessionId(), s.getTitle(), s.getUpdatedAt()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionDetailResponse> getSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatSession session = chatSessionService.getSession(sessionId);
        return ResponseEntity.ok(new SessionDetailResponse(session.getSessionId(), session.getUserId(),
                session.getTitle(), session.getActiveBranchId(), session.getCreatedAt(), session.getUpdatedAt()));
    }

    @PutMapping("/{sessionId}")
    public ResponseEntity<Void> updateSession(
            @PathVariable UUID sessionId,
            @RequestBody UpdateSessionRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        chatSessionService.updateSessionTitle(sessionId, request.getTitle());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        chatSessionService.deleteSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    // DTOs
    public static class CreateSessionRequest {
        private String title;

        public CreateSessionRequest() {}

        public CreateSessionRequest(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }
    }

    public static class CreateSessionResponse {
        private UUID sessionId;
        private String title;

        public CreateSessionResponse(UUID sessionId, String title) {
            this.sessionId = sessionId;
            this.title = title;
        }

        public UUID getSessionId() {
            return sessionId;
        }

        public String getTitle() {
            return title;
        }
    }

    public static class SessionListResponse {
        private UUID sessionId;
        private String title;
        private java.time.LocalDateTime updatedAt;

        public SessionListResponse(UUID sessionId, String title, java.time.LocalDateTime updatedAt) {
            this.sessionId = sessionId;
            this.title = title;
            this.updatedAt = updatedAt;
        }

        public UUID getSessionId() {
            return sessionId;
        }

        public String getTitle() {
            return title;
        }

        public java.time.LocalDateTime getUpdatedAt() {
            return updatedAt;
        }
    }

    public static class SessionDetailResponse {
        private UUID sessionId;
        private UUID userId;
        private String title;
        private UUID activeBranchId;
        private java.time.LocalDateTime createdAt;
        private java.time.LocalDateTime updatedAt;

        public SessionDetailResponse(UUID sessionId, UUID userId, String title, UUID activeBranchId,
                                    java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
            this.sessionId = sessionId;
            this.userId = userId;
            this.title = title;
            this.activeBranchId = activeBranchId;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }

        public UUID getSessionId() {
            return sessionId;
        }

        public UUID getUserId() {
            return userId;
        }

        public String getTitle() {
            return title;
        }

        public UUID getActiveBranchId() {
            return activeBranchId;
        }

        public java.time.LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public java.time.LocalDateTime getUpdatedAt() {
            return updatedAt;
        }
    }

    public static class UpdateSessionRequest {
        private String title;

        public UpdateSessionRequest() {}

        public UpdateSessionRequest(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }
    }
}
