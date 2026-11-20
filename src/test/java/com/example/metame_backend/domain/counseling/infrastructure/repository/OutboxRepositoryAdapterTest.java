package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(OutboxRepositoryAdapter.class)
class OutboxRepositoryAdapterTest {

    @Autowired OutboxRepositoryAdapter outbox;

    @Test
    void unpublishedEventsComeBackInOrderAndPublishedOnesDisappear() {
        LocalDateTime base = LocalDateTime.of(2026, 11, 9, 10, 0);
        OutboxEvent early = new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, UUID.randomUUID(), "{}", base);
        OutboxEvent late = new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, UUID.randomUUID(), "{}",
                base.plusSeconds(5));
        outbox.append(late);
        outbox.append(early);

        assertThat(outbox.lockUnpublished(10)).extracting(OutboxEvent::eventId)
                .containsExactly(early.eventId(), late.eventId());

        outbox.markPublished(early.eventId(), base.plusSeconds(6));

        assertThat(outbox.lockUnpublished(10)).extracting(OutboxEvent::eventId).containsExactly(late.eventId());
    }

    @Test
    void failuresAreCountedAndOnceTheLimitIsReachedTheEventLeavesThePendingList() {
        LocalDateTime base = LocalDateTime.of(2026, 11, 9, 10, 0);
        OutboxEvent broken = new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, UUID.randomUUID(), "{}", base);
        outbox.append(broken);

        assertThat(outbox.recordFailure(broken.eventId(), "IllegalStateException", 2, base.plusSeconds(1))).isFalse();
        assertThat(outbox.lockUnpublished(10)).extracting(OutboxEvent::eventId).containsExactly(broken.eventId());

        assertThat(outbox.recordFailure(broken.eventId(), "IllegalStateException", 2, base.plusSeconds(2))).isTrue();
        assertThat(outbox.lockUnpublished(10)).isEmpty();
    }
}
