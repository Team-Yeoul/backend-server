package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageJpaRepository extends JpaRepository<ChatMessageEntity, UUID> {
    List<ChatMessageEntity> findByBranchIdOrderByCreatedAtAsc(UUID branchId);
    List<ChatMessageEntity> findBySideThreadIdOrderByCreatedAtAsc(UUID sideThreadId);
}
