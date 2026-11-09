package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(CrisisLogRepositoryAdapter.class)
class CrisisLogRepositoryAdapterTest {

    @Autowired CrisisLogRepositoryAdapter adapter;
    @Autowired CrisisLogJpa jpa;

    @Test
    void recordKeepsKeywordStageAndActionButNoMessageText() {
        UUID user = UUID.randomUUID();
        adapter.record(user, "죽고싶", CrisisStage.INPUT, CrisisAction.SAFE_RESPONSE);

        assertThat(jpa.findAll()).singleElement().satisfies(log -> {
            assertThat(log.getUserId()).isEqualTo(user);
            assertThat(log.getDetectedKeyword()).isEqualTo("죽고싶");
            assertThat(log.getFilterStage()).isEqualTo("INPUT");
            assertThat(log.getActionTaken()).isEqualTo("SAFE_RESPONSE");
        });
    }
}
