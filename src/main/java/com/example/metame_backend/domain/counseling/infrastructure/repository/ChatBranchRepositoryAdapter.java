package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatBranchEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ChatBranchRepositoryAdapter implements ChatBranchRepositoryPort {

    private final ChatBranchJpaRepository jpaRepository;

    @Override
    public ChatBranch save(ChatBranch branch) {
        return jpaRepository.save(ChatBranchEntity.fromDomain(branch)).toDomain();
    }

    @Override
    public Optional<ChatBranch> findById(UUID branchId) {
        return jpaRepository.findById(branchId).map(ChatBranchEntity::toDomain);
    }

    @Override
    public long countBySessionId(UUID sessionId) {
        return jpaRepository.countBySessionId(sessionId);
    }

    @Override
    public List<ChatBranch> findBySessionId(UUID sessionId) {
        return jpaRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .map(ChatBranchEntity::toDomain)
                .toList();
    }
}
