package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MessageFeedbackRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MessageFeedbackServiceTest {

    @Mock GetChatSessionUseCase getChatSession;
    @Mock ChatMessageRepositoryPort messages;
    @Mock MessageFeedbackRepositoryPort feedbacks;

    MessageFeedbackService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID messageId = UUID.randomUUID();
    final LocalDateTime earlier = LocalDateTime.of(2026, 11, 8, 9, 0);

    @BeforeEach
    void setup() {
        service = new MessageFeedbackService(getChatSession, messages, feedbacks);
    }

    private ChatMessage message(ChatRole role, UUID inSession) {
        return ChatMessage.builder().messageId(messageId).sessionId(inSession).branchId(UUID.randomUUID())
                .role(role).createdAt(earlier).build();
    }

    @Nested
    class Save {

        @Test
        void newFeedbackOnAnAssistantMessageIsStoredWithTrimmedTextAndNoBlankText() {
            given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.ASSISTANT, sessionId)));
            given(feedbacks.findByMessageId(messageId)).willReturn(Optional.empty());
            given(feedbacks.save(any())).willAnswer(inv -> inv.getArgument(0));

            MessageFeedback saved = service.save(userId, sessionId, messageId, FeedbackRating.BAD,
                    List.of(FeedbackReason.TOO_LONG, FeedbackReason.TOO_LONG), "   ");

            assertThat(saved.rating()).isEqualTo(FeedbackRating.BAD);
            assertThat(saved.reasonTags()).containsExactly(FeedbackReason.TOO_LONG);
            assertThat(saved.text()).isNull();
            assertThat(saved.feedbackId()).isNotNull();
        }

        @Test
        void overwritingKeepsTheFeedbackIdAndOriginalCreationTime() {
            UUID existingId = UUID.randomUUID();
            given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.ASSISTANT, sessionId)));
            given(feedbacks.findByMessageId(messageId)).willReturn(Optional.of(new MessageFeedback(existingId,
                    messageId, FeedbackRating.GOOD, List.of(), null, earlier, earlier)));
            given(feedbacks.save(any())).willAnswer(inv -> inv.getArgument(0));

            MessageFeedback saved = service.save(userId, sessionId, messageId, FeedbackRating.BAD,
                    List.of(FeedbackReason.MEMORY_WRONG), " 기억이 틀렸어요 ");

            ArgumentCaptor<MessageFeedback> captor = ArgumentCaptor.forClass(MessageFeedback.class);
            verify(feedbacks).save(captor.capture());
            assertThat(captor.getValue().feedbackId()).isEqualTo(existingId);
            assertThat(captor.getValue().createdAt()).isEqualTo(earlier);
            assertThat(saved.text()).isEqualTo("기억이 틀렸어요");
        }

        @Test
        void userMessageCannotReceiveFeedback() {
            given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.USER, sessionId)));

            assertThatThrownBy(() -> service.save(userId, sessionId, messageId, FeedbackRating.GOOD, List.of(), null))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
            verify(feedbacks, never()).save(any());
        }

        @Test
        void messageFromAnotherSessionLooksNotFound() {
            given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.ASSISTANT, UUID.randomUUID())));

            assertThatThrownBy(() -> service.save(userId, sessionId, messageId, FeedbackRating.GOOD, List.of(), null))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
            verify(feedbacks, never()).save(any());
        }

        @Test
        void textOfExactlyTheLimitIsAcceptedAndOneMoreIsRejected() {
            given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.ASSISTANT, sessionId)));
            given(feedbacks.findByMessageId(messageId)).willReturn(Optional.empty());
            given(feedbacks.save(any())).willAnswer(inv -> inv.getArgument(0));

            service.save(userId, sessionId, messageId, FeedbackRating.GOOD, null, "가".repeat(1000));

            assertThatThrownBy(() -> service.save(userId, sessionId, messageId, FeedbackRating.GOOD, null,
                    "가".repeat(1001)))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
        }

        @Test
        void missingRatingIsRejectedBeforeAnyLookup() {
            assertThatThrownBy(() -> service.save(userId, sessionId, messageId, null, List.of(), null))
                    .isInstanceOf(BusinessException.class);
            verify(messages, never()).findById(any());
        }
    }

    @Test
    void deleteChecksOwnershipBeforeRemovingFeedback() {
        given(messages.findById(messageId)).willReturn(Optional.of(message(ChatRole.ASSISTANT, sessionId)));

        service.delete(userId, sessionId, messageId);

        verify(getChatSession).getSession(userId, sessionId);
        verify(feedbacks).deleteByMessageId(messageId);
    }

    @Test
    void notOwnedSessionNeverReachesTheFeedbackStore() {
        given(getChatSession.getSession(userId, sessionId)).willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        assertThatThrownBy(() -> service.find(userId, sessionId, messageId)).isInstanceOf(BusinessException.class);
        verify(feedbacks, never()).findByMessageId(any());
    }
}
