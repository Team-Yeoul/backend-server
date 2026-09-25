package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatMessageService implements SendChatMessageUseCase {

    private final ChatMessageRepositoryPort chatMessageRepository;

    @Override
    @Transactional
    public ChatMessage sendMessage(UUID sessionId, UUID branchId, ChatRole role, String content) {
        UUID messageId = UUID.randomUUID();
        UUID revisionId = UUID.randomUUID();

        // 첫 revision 자동 생성
        MessageRevision revision = MessageRevision.builder()
                .revisionId(revisionId)
                .messageId(messageId)
                .revisionNo(1)
                .content(content)
                .createdAt(LocalDateTime.now())
                .build();

        ChatMessage message = ChatMessage.builder()
                .messageId(messageId)
                .sessionId(sessionId)
                .branchId(branchId)
                .sideThreadId(null)
                .role(role)
                .activeRevisionId(revisionId)
                .createdAt(LocalDateTime.now())
                .build();

        ChatMessage saved = chatMessageRepository.save(message);
        chatMessageRepository.saveRevision(revision);

        log.info("Chat message created: messageId={}, role={}", messageId, role);
        return saved;
    }

    @Override
    @Transactional
    public ChatMessage reviseMessage(UUID messageId, String newContent) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        // 다음 revision 번호 계산
        int nextRevisionNo = chatMessageRepository.findRevisionsByMessageId(messageId).size() + 1;

        MessageRevision newRevision = MessageRevision.builder()
                .revisionId(UUID.randomUUID())
                .messageId(messageId)
                .revisionNo(nextRevisionNo)
                .content(newContent)
                .createdAt(LocalDateTime.now())
                .build();

        chatMessageRepository.saveRevision(newRevision);

        log.info("Chat message revised: messageId={}, revisionNo={}", messageId, nextRevisionNo);
        return message;
    }

    @Override
    public List<ChatMessage> listBranchMessages(UUID branchId) {
        return chatMessageRepository.findByBranchId(branchId);
    }
}
