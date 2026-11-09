package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(MessageFeedbackRepositoryAdapter.class)
class MessageFeedbackRepositoryAdapterTest {

    @Autowired MessageFeedbackRepositoryAdapter feedbacks;

    final LocalDateTime now = LocalDateTime.of(2026, 11, 9, 10, 0);

    @Test
    void reasonTagsAndTextRoundTrip() {
        UUID messageId = UUID.randomUUID();
        feedbacks.save(new MessageFeedback(UUID.randomUUID(), messageId, FeedbackRating.BAD,
                List.of(FeedbackReason.CONTEXT_MISSED, FeedbackReason.TOO_SHORT), "앞 얘기를 잊었어요", now, now));

        assertThat(feedbacks.findByMessageId(messageId)).hasValueSatisfying(found -> {
            assertThat(found.rating()).isEqualTo(FeedbackRating.BAD);
            assertThat(found.reasonTags()).containsExactly(FeedbackReason.CONTEXT_MISSED, FeedbackReason.TOO_SHORT);
            assertThat(found.text()).isEqualTo("앞 얘기를 잊었어요");
        });
    }

    @Test
    void emptyReasonListAndDeleteWork() {
        UUID messageId = UUID.randomUUID();
        feedbacks.save(new MessageFeedback(UUID.randomUUID(), messageId, FeedbackRating.GOOD, List.of(), null, now, now));
        assertThat(feedbacks.findByMessageId(messageId)).hasValueSatisfying(f -> assertThat(f.reasonTags()).isEmpty());

        feedbacks.deleteByMessageId(messageId);

        assertThat(feedbacks.findByMessageId(messageId)).isEmpty();
    }
}
