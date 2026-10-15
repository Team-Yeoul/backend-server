package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatRole;

import java.util.List;
import java.util.UUID;

public interface SendChatMessageUseCase {
    ChatMessageResult sendMessage(UUID userId, UUID sessionId, UUID branchId, ChatRole role, String content);
    ChatMessageResult reviseMessage(UUID userId, UUID sessionId, UUID messageId, String newContent);
    List<ChatMessageResult> listBranchMessages(UUID userId, UUID sessionId, UUID branchId);
}
