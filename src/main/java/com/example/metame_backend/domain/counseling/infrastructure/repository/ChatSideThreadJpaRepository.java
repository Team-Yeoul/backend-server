package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatSideThreadEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ChatSideThreadJpaRepository extends JpaRepository<ChatSideThreadEntity, UUID> {

    long countByBranchId(UUID branchId);
}
