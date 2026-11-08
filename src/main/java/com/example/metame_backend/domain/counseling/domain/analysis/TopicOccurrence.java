package com.example.metame_backend.domain.counseling.domain.analysis;

import java.time.LocalDateTime;
import java.util.UUID;

/** 특정 세션·브랜치에서 주제가 나타난 사건 (명세 §24). 사이드 스레드에서 생긴 것도 포함한다. */
public record TopicOccurrence(
        UUID occurrenceId,
        UUID topicId,
        UUID sessionId,
        UUID branchId,
        UUID sideThreadId,
        String localSummary,
        double confidence,
        LocalDateTime firstObservedAt,
        LocalDateTime lastObservedAt,
        String analysisVersion) {}
