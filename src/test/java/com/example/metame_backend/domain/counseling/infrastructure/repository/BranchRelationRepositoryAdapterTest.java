package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.branch.BranchRelation;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(BranchRelationRepositoryAdapter.class)
class BranchRelationRepositoryAdapterTest {

    @Autowired BranchRelationRepositoryAdapter relations;

    @Test
    void relationRoundTripsWithItsCanonicalBranchOrder() {
        UUID session = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        BranchRelation r = BranchRelation.canonical(UUID.randomUUID(), session, second, first, UUID.randomUUID(),
                BranchRelationType.ALTERNATIVE_PERSPECTIVE, 0.6, "다른 관점", "analysis-v1", LocalDateTime.now());
        relations.save(r);

        assertThat(relations.findBySession(session)).singleElement().satisfies(found -> {
            assertThat(found.type()).isEqualTo(BranchRelationType.ALTERNATIVE_PERSPECTIVE);
            assertThat(found.branchAId().compareTo(found.branchBId())).isLessThan(0);
            assertThat(found.summary()).isEqualTo("다른 관점");
        });
    }

    @Test
    void accountDeletionRemovesOnlyThatUsersBranchRelations() {
        // 세션 소유자 확인을 위해 세션 행을 직접 넣는다
        UUID mine = UUID.randomUUID();
        UUID theirs = UUID.randomUUID();
        UUID mySession = UUID.randomUUID();
        UUID otherSession = UUID.randomUUID();
        session(mySession, mine);
        session(otherSession, theirs);
        relations.save(BranchRelation.canonical(UUID.randomUUID(), mySession, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), BranchRelationType.CHANGE, 0.5, "", "v", LocalDateTime.now()));
        relations.save(BranchRelation.canonical(UUID.randomUUID(), otherSession, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), BranchRelationType.CHANGE, 0.5, "", "v", LocalDateTime.now()));

        branchJpa.deleteForUser(mine);

        assertThat(relations.findBySession(mySession)).isEmpty();
        assertThat(relations.findBySession(otherSession)).hasSize(1);
    }

    @Autowired BranchRelationJpa branchJpa;
    @Autowired jakarta.persistence.EntityManager em;

    private void session(UUID sessionId, UUID owner) {
        em.createNativeQuery("INSERT INTO ai_chat_sessions (session_id, user_id, title, created_at, updated_at) "
                        + "VALUES (?1, ?2, 't', now(), now())")
                .setParameter(1, sessionId).setParameter(2, owner).executeUpdate();
    }
}
