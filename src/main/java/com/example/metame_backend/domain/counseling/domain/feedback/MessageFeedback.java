package com.example.metame_backend.domain.counseling.domain.feedback;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * AI 답변 한 개에 대한 사용자 평가 (명세 §64). 메시지당 하나이며 다시 남기면 덮어쓴다.
 * 명세 §65: 피드백은 응답 깊이·말투·검색 순위 같은 보정에만 쓰고, 사용자 사실·인사이트 신뢰도·안전 정책은 바꾸지 않는다.
 * 이 항목은 저장만 하며 보정 로직은 아직 연결하지 않았다.
 */
public record MessageFeedback(
        UUID feedbackId,
        UUID messageId,
        FeedbackRating rating,
        List<FeedbackReason> reasonTags,
        String text,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
