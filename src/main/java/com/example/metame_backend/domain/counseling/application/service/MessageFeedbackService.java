package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MessageFeedbackUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MessageFeedbackRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class MessageFeedbackService implements MessageFeedbackUseCase {

    /** 피드백 자유 입력 최대 길이. 명세에는 값이 없어 설계 기본값으로 둔다. */
    static final int MAX_TEXT_LENGTH = 1000;

    private final GetChatSessionUseCase getChatSession;
    private final ChatMessageRepositoryPort messages;
    private final MessageFeedbackRepositoryPort feedbacks;

    @Override
    public MessageFeedback save(UUID userId, UUID sessionId, UUID messageId, FeedbackRating rating,
                                List<FeedbackReason> reasonTags, String text) {
        if (rating == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "평가(GOOD 또는 BAD)를 입력해주세요.");
        }
        requireAssistantMessage(userId, sessionId, messageId);
        String normalizedText = text == null || text.isBlank() ? null : text.strip();
        if (normalizedText != null && normalizedText.length() > MAX_TEXT_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "피드백은 " + MAX_TEXT_LENGTH + "자를 넘을 수 없습니다.");
        }
        List<FeedbackReason> reasons = reasonTags == null ? List.of() : reasonTags.stream().distinct().toList();
        LocalDateTime now = LocalDateTime.now();
        Optional<MessageFeedback> existing = feedbacks.findByMessageId(messageId);
        return feedbacks.save(new MessageFeedback(
                existing.map(MessageFeedback::feedbackId).orElseGet(UUID::randomUUID),
                messageId, rating, reasons, normalizedText,
                existing.map(MessageFeedback::createdAt).orElse(now), now));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MessageFeedback> find(UUID userId, UUID sessionId, UUID messageId) {
        requireAssistantMessage(userId, sessionId, messageId);
        return feedbacks.findByMessageId(messageId);
    }

    @Override
    public void delete(UUID userId, UUID sessionId, UUID messageId) {
        requireAssistantMessage(userId, sessionId, messageId);
        feedbacks.deleteByMessageId(messageId);
    }

    // 세션 소유를 확인하고, 메시지가 이 세션의 AI 답변인지 확인한다
    private ChatMessage requireAssistantMessage(UUID userId, UUID sessionId, UUID messageId) {
        getChatSession.getSession(userId, sessionId);
        ChatMessage message = messages.findById(messageId)
                .filter(m -> m.getSessionId().equals(sessionId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));
        if (message.getRole() != ChatRole.ASSISTANT) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "AI 답변에만 피드백을 남길 수 있습니다.");
        }
        return message;
    }
}
