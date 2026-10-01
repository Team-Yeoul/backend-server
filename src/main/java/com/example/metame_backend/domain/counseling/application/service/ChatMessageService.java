package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.MessageGeneration;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatMessageService implements SendChatMessageUseCase {

    private final ChatMessageRepositoryPort chatMessageRepository;
    private final ChatBranchRepositoryPort chatBranchRepository;
    private final GetChatSessionUseCase getChatSessionUseCase;

    @Override
    @Transactional
    public ChatMessageResult sendMessage(UUID userId, UUID sessionId, UUID branchId, ChatRole role, String content) {
        requireOwnedBranch(userId, sessionId, branchId);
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
        return new ChatMessageResult(saved, revision.getContent());
    }

    @Override
    @Transactional
    public ChatMessageResult reviseMessage(UUID userId, UUID sessionId, UUID messageId, String newContent) {
        getChatSessionUseCase.getSession(userId, sessionId);
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));
        if (!message.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        requireOwnedBranch(userId, sessionId, message.getBranchId());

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
        ChatMessage updated = chatMessageRepository.save(message.toBuilder()
                .activeRevisionId(newRevision.getRevisionId())
                .selectedGenerationId(null)
                .build());

        log.info("Chat message revised: messageId={}, revisionNo={}", messageId, nextRevisionNo);
        return new ChatMessageResult(updated, newContent);
    }

    @Override
    public List<ChatMessageResult> listBranchMessages(UUID userId, UUID sessionId, UUID branchId) {
        requireOwnedBranch(userId, sessionId, branchId);
        List<ChatMessage> messages = chatMessageRepository.findByBranchId(branchId);
        if (messages.stream().anyMatch(message -> !message.getSessionId().equals(sessionId))) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        // Load active content in batches so history does not issue one query per message.
        var revisionIds = messages.stream().map(ChatMessage::getActiveRevisionId)
                .filter(Objects::nonNull).toList();
        var generationIds = messages.stream().map(ChatMessage::getSelectedGenerationId)
                .filter(Objects::nonNull).toList();
        var revisions = chatMessageRepository.findRevisionsByIds(revisionIds).stream()
                .collect(Collectors.toMap(MessageRevision::getRevisionId, Function.identity()));
        var generations = chatMessageRepository.findGenerationsByIds(generationIds).stream()
                .collect(Collectors.toMap(MessageGeneration::getGenerationId, Function.identity()));
        return messages.stream().map(message -> {
            if (message.getSelectedGenerationId() != null) {
                MessageGeneration generation = generations.get(message.getSelectedGenerationId());
                if (generation == null || !generation.getMessageId().equals(message.getMessageId())) {
                    throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
                }
                return new ChatMessageResult(message, generation.getContent());
            }
            MessageRevision revision = revisions.get(message.getActiveRevisionId());
            if (revision == null || !revision.getMessageId().equals(message.getMessageId())) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
            }
            return new ChatMessageResult(message, revision.getContent());
        }).toList();
    }

    private void requireOwnedBranch(UUID userId, UUID sessionId, UUID branchId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        var branch = chatBranchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!branch.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
