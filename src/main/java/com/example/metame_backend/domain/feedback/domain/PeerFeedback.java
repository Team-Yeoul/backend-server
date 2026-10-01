package com.example.metame_backend.domain.feedback.domain;

import java.time.Instant;
import java.util.UUID;

public record PeerFeedback(UUID feedbackId, UUID invitationId, String strengths, String growthAreas,
                           String impression, Instant createdAt) {
    public record Invitation(UUID invitationId, UUID userId, String tokenHash, Instant expiresAt,
                             Instant createdAt, Instant submittedAt, Instant revokedAt) {
        public boolean available(Instant now) {
            return submittedAt == null && revokedAt == null && expiresAt.isAfter(now);
        }
    }
}
