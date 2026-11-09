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
}
