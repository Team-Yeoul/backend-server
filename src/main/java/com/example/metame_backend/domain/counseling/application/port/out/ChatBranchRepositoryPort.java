package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatBranch;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatBranchRepositoryPort {
    ChatBranch save(ChatBranch branch);
    Optional<ChatBranch> findById(UUID branchId);
    List<ChatBranch> findBySessionId(UUID sessionId);
    long countBySessionId(UUID sessionId);
}
