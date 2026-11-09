package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.branch.BranchRelation;

import java.util.List;
import java.util.UUID;

public interface BranchRelationStorePort {

    void save(BranchRelation relation);

    List<BranchRelation> findBySession(UUID sessionId);
}
