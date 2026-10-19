package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ChatSideThreadRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatSideThreadEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ChatSideThreadRepositoryAdapter implements ChatSideThreadRepositoryPort {

    private final ChatSideThreadJpaRepository jpaRepository;

    @Override
    public ChatSideThread save(ChatSideThread sideThread) {
        return jpaRepository.save(ChatSideThreadEntity.fromDomain(sideThread)).toDomain();
    }

    @Override
    public long countByBranchId(UUID branchId) {
        return jpaRepository.countByBranchId(branchId);
    }

    @Override
    public Optional<ChatSideThread> findById(UUID sideThreadId) {
        return jpaRepository.findById(sideThreadId).map(ChatSideThreadEntity::toDomain);
    }
}
