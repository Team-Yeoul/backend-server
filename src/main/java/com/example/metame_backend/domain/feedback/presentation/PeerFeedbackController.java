package com.example.metame_backend.domain.feedback.presentation;

import com.example.metame_backend.domain.feedback.application.service.PeerFeedbackService;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PeerFeedbackController {
    private final PeerFeedbackService service;
    public record AnswerRequest(@NotBlank @Size(max=2000) String strengths,
                                @NotBlank @Size(max=2000) String growthAreas,
                                @NotBlank @Size(max=2000) String impression) {}

    @PostMapping("/v1/users/me/peer-feedback/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public PeerFeedbackService.InvitationResponse invite(@AuthenticationPrincipal CustomUserDetails user) {
        return service.invite(user.getUserId());
    }
    @DeleteMapping("/v1/users/me/peer-feedback/invitations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal CustomUserDetails user, @PathVariable UUID id) {
        service.revoke(user.getUserId(), id);
    }
    @GetMapping("/v1/users/me/peer-feedback")
    public PeerFeedbackService.FeedbackPage list(@AuthenticationPrincipal CustomUserDetails user,
            @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(user.getUserId(), page, size);
    }
    @GetMapping("/v1/peer-feedback/{token}")
    public Map<String, Object> invitation(@PathVariable String token) {
        return Map.of("expires_at", service.expiresAt(token));
    }
    @PostMapping("/v1/peer-feedback/{token}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> submit(@PathVariable String token, @Valid @RequestBody AnswerRequest request) {
        service.submit(token, request.strengths(), request.growthAreas(), request.impression());
        return Map.of("submitted", true);
    }
}
