package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatSideThread;

import java.util.Optional;
import java.util.UUID;

public interface ChatSideThreadRepositoryPort {
    ChatSideThread save(ChatSideThread sideThread);
    Optional<ChatSideThread> findById(UUID sideThreadId);
    long countByBranchId(UUID branchId);
}
