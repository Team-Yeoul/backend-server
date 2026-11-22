package com.example.metame_backend.domain.feedback.application.service;

import com.example.metame_backend.domain.feedback.application.port.out.PeerFeedbackRepositoryPort;
import com.example.metame_backend.domain.feedback.domain.PeerFeedback;
import com.example.metame_backend.domain.feedback.domain.PeerFeedback.Invitation;
import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

@Service
public class PeerFeedbackService {
    private final PeerFeedbackRepositoryPort repository;
    private final Clock clock;
    private final NotificationUseCase notificationUseCase;
    private final String frontendUrl;
    private final SecureRandom random = new SecureRandom();
    public record InvitationResponse(UUID invitationId, String inviteUrl, Instant expiresAt) {}
    public record FeedbackPage(List<PeerFeedback> feedbacks, long totalElements, int page, int size) {}

    public PeerFeedbackService(PeerFeedbackRepositoryPort repository, Clock clock, NotificationUseCase notificationUseCase,
                              @Value("${metame.frontend-url:https://metame.kro.kr}") String frontendUrl) {
        this.repository = repository; this.clock = clock; this.notificationUseCase = notificationUseCase;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Transactional
    public InvitationResponse invite(UUID userId) {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        Invitation invitation = new Invitation(UUID.randomUUID(), userId, hash(token), now.plus(Duration.ofDays(7)), now, null, null);
        repository.saveInvitation(invitation);
        return new InvitationResponse(invitation.invitationId(), frontendUrl + "/feedback/" + token, invitation.expiresAt());
    }

    public Instant expiresAt(String token) { return available(token).expiresAt(); }

    @Transactional
    public void submit(String token, String strengths, String growthAreas, String impression) {
        Invitation invitation = available(token);
        Instant now = clock.instant();
        if (!repository.claim(invitation.invitationId(), now)) throw new BusinessException(ErrorCode.FEEDBACK_INVITATION_UNAVAILABLE);
        UUID feedbackId = UUID.randomUUID();
        repository.saveFeedback(new PeerFeedback(feedbackId, invitation.invitationId(), strengths.strip(),
                growthAreas.strip(), impression.strip(), now));
        // 초대한 사용자에게 친구 평가가 도착했음을 알린다.
        notificationUseCase.record(invitation.userId(), NotificationType.FRIEND_RESPONSE,
                "친구 평가가 도착했어요", "친구가 나에 대한 평가를 남겼어요.", feedbackId.toString());
    }

    public FeedbackPage list(UUID userId, int page, int size) {
        if (page < 1 || page > 10000 || size < 1 || size > 100) throw new BusinessException(ErrorCode.INVALID_REQUEST);
        return new FeedbackPage(repository.list(userId, size, (page - 1) * size), repository.count(userId), page, size);
    }

    @Transactional
    public void revoke(UUID userId, UUID invitationId) {
        if (!repository.revoke(userId, invitationId, clock.instant())) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
    }

    private Invitation available(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        Invitation invitation = repository.findByTokenHash(hash(token))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!invitation.available(clock.instant())) throw new BusinessException(ErrorCode.FEEDBACK_INVITATION_UNAVAILABLE);
        return invitation;
    }

    private String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
