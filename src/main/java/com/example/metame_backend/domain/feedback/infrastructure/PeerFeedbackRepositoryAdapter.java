package com.example.metame_backend.domain.feedback.infrastructure;

import com.example.metame_backend.domain.feedback.application.port.out.PeerFeedbackRepositoryPort;
import com.example.metame_backend.domain.feedback.domain.PeerFeedback;
import com.example.metame_backend.domain.feedback.domain.PeerFeedback.Invitation;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.time.*;
import java.util.*;

@Repository
@RequiredArgsConstructor
public class PeerFeedbackRepositoryAdapter implements PeerFeedbackRepositoryPort {
    private final JdbcClient jdbc;
    private OffsetDateTime utc(Instant time) { return time.atOffset(ZoneOffset.UTC); }
    private Instant instant(OffsetDateTime time) { return time == null ? null : time.toInstant(); }

    public void saveInvitation(Invitation i) {
        jdbc.sql("INSERT INTO peer_feedback_invitations(invitation_id,user_id,token_hash,expires_at,created_at) VALUES (:id,:user,:hash,:expires,:created)")
                .param("id", i.invitationId()).param("user", i.userId()).param("hash", i.tokenHash())
                .param("expires", utc(i.expiresAt())).param("created", utc(i.createdAt())).update();
    }
    public Optional<Invitation> findByTokenHash(String hash) {
        return jdbc.sql("SELECT * FROM peer_feedback_invitations WHERE token_hash=:hash").param("hash", hash)
                .query((rs, n) -> new Invitation(rs.getObject("invitation_id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getString("token_hash"), instant(rs.getObject("expires_at", OffsetDateTime.class)),
                        instant(rs.getObject("created_at", OffsetDateTime.class)), instant(rs.getObject("submitted_at", OffsetDateTime.class)),
                        instant(rs.getObject("revoked_at", OffsetDateTime.class)))).optional();
    }
    public boolean claim(UUID id, Instant now) {
        return jdbc.sql("UPDATE peer_feedback_invitations SET submitted_at=:now WHERE invitation_id=:id AND submitted_at IS NULL AND revoked_at IS NULL AND expires_at>:now")
                .param("now", utc(now)).param("id", id).update() == 1;
    }
    public void saveFeedback(PeerFeedback f) {
        jdbc.sql("INSERT INTO peer_feedback_answers(feedback_id,invitation_id,strengths,growth_areas,impression,created_at) VALUES (:id,:invitation,:strengths,:growth,:impression,:created)")
                .param("id", f.feedbackId()).param("invitation", f.invitationId()).param("strengths", f.strengths())
                .param("growth", f.growthAreas()).param("impression", f.impression()).param("created", utc(f.createdAt())).update();
    }
    public boolean revoke(UUID userId, UUID invitationId, Instant now) {
        return jdbc.sql("UPDATE peer_feedback_invitations SET revoked_at=:now WHERE invitation_id=:id AND user_id=:user")
                .param("id", invitationId).param("user", userId).param("now", utc(now)).update() == 1;
    }
    public List<PeerFeedback> list(UUID userId, int limit, int offset) {
        return jdbc.sql("SELECT f.* FROM peer_feedback_answers f JOIN peer_feedback_invitations i ON i.invitation_id=f.invitation_id WHERE i.user_id=:user ORDER BY f.created_at DESC, f.feedback_id LIMIT :limit OFFSET :offset")
                .param("user", userId).param("limit", limit).param("offset", offset)
                .query((rs, n) -> new PeerFeedback(rs.getObject("feedback_id", UUID.class), rs.getObject("invitation_id", UUID.class),
                        rs.getString("strengths"), rs.getString("growth_areas"), rs.getString("impression"),
                        instant(rs.getObject("created_at", OffsetDateTime.class)))).list();
    }
    public long count(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM peer_feedback_answers f JOIN peer_feedback_invitations i ON i.invitation_id=f.invitation_id WHERE i.user_id=:user")
                .param("user", userId).query(Long.class).single();
    }
}
