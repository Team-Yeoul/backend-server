package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.BranchRelationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BranchRelationJpa extends JpaRepository<BranchRelationEntity, UUID> {

    List<BranchRelationEntity> findBySessionId(UUID sessionId);
}
