package com.example.metame_backend.domain.feedback.application.port.out;

import com.example.metame_backend.domain.feedback.domain.PeerFeedback;
import com.example.metame_backend.domain.feedback.domain.PeerFeedback.Invitation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PeerFeedbackRepositoryPort {
    void saveInvitation(Invitation invitation);
    Optional<Invitation> findByTokenHash(String hash);
    boolean claim(UUID invitationId, Instant now);
    void saveFeedback(PeerFeedback feedback);
    boolean revoke(UUID userId, UUID invitationId, Instant now);
    List<PeerFeedback> list(UUID userId, int limit, int offset);
    long count(UUID userId);
}
