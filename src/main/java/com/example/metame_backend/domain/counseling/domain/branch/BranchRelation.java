package com.example.metame_backend.domain.counseling.domain.branch;

import java.time.LocalDateTime;
import java.util.UUID;

/** 같은 주제를 다루는 두 브랜치의 관계. branchAId는 항상 branchBId보다 작은 쪽이다(순서 고정). */
public record BranchRelation(UUID relationId, UUID sessionId, UUID branchAId, UUID branchBId, UUID topicId,
                             BranchRelationType type, double confidence, String summary, String analysisVersion,
                             LocalDateTime createdAt) {

    public static BranchRelation canonical(UUID relationId, UUID sessionId, UUID first, UUID second, UUID topicId,
                                           BranchRelationType type, double confidence, String summary,
                                           String analysisVersion, LocalDateTime createdAt) {
        boolean ordered = first.compareTo(second) < 0;
        return new BranchRelation(relationId, sessionId, ordered ? first : second, ordered ? second : first, topicId,
                type, confidence, summary, analysisVersion, createdAt);
    }
}
