package com.example.metame_backend.domain.counseling.domain.analysis;

import java.time.LocalDateTime;
import java.util.UUID;

public record TopicRelation(
        UUID relationId,
        UUID fromTopicId,
        UUID toTopicId,
        RelationType relationType,
        double confidence,
        String relationSummary,
        String analysisVersion,
        LocalDateTime createdAt) {}
