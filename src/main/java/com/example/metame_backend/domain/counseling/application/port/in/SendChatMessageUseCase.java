package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;

import java.util.List;
import java.util.UUID;

public interface SendChatMessageUseCase {
    ChatMessage sendMessage(UUID sessionId, UUID branchId, ChatRole role, String content);
    ChatMessage reviseMessage(UUID messageId, String newContent);
    List<ChatMessage> listBranchMessages(UUID branchId);
}
