package com.example.metame_backend.domain.counseling.domain.analysis;

import java.time.LocalDateTime;
import java.util.UUID;

/** 사용자의 장기 주제 (명세 §20). 여러 세션을 가로질러 존재한다. */
public record UserTopic(
        UUID topicId,
        UUID userId,
        String title,
        String summary,
        TopicStatus status,
        UUID mergedIntoTopicId,
        String analysisVersion,
        LocalDateTime firstObservedAt,
        LocalDateTime lastObservedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
