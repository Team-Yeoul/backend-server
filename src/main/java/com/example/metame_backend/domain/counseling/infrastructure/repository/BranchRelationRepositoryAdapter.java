package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationStorePort;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelation;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;
import com.example.metame_backend.domain.counseling.infrastructure.entity.BranchRelationEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class BranchRelationRepositoryAdapter implements BranchRelationStorePort {

    private final BranchRelationJpa relations;

    @Override
    public void save(BranchRelation r) {
        relations.save(BranchRelationEntity.builder()
                .relationId(r.relationId()).sessionId(r.sessionId()).branchAId(r.branchAId()).branchBId(r.branchBId())
                .topicId(r.topicId()).relationType(r.type().name()).confidence(ScoreValues.toBigDecimal(r.confidence()))
                .relationSummary(r.summary()).analysisVersion(r.analysisVersion()).createdAt(r.createdAt()).build());
    }

    @Override
    public List<BranchRelation> findBySession(UUID sessionId) {
        return relations.findBySessionId(sessionId).stream().map(e -> new BranchRelation(e.getRelationId(),
                e.getSessionId(), e.getBranchAId(), e.getBranchBId(), e.getTopicId(),
                BranchRelationType.valueOf(e.getRelationType()), ScoreValues.toDouble(e.getConfidence()),
                e.getRelationSummary(), e.getAnalysisVersion(), e.getCreatedAt())).toList();
    }
}
