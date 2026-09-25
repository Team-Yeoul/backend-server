package com.example.metame_backend.domain.counseling.application;

import com.example.metame_backend.domain.counseling.infrastructure.persistence.*;
import com.example.metame_backend.domain.counseling.domain.model.*;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ChatMessageService {
    private final ChatMessageRepository chatMessageRepository;
    private final MessageRevisionRepository messageRevisionRepository;
    private final MessageGenerationRepository messageGenerationRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatBranchRepository chatBranchRepository;

    public ChatMessage createMessage(UUID sessionId, UUID branchId, ChatRole role, String content) {
        // Session & Branch 존재 확인
        chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "세션을 찾을 수 없습니다."));

        chatBranchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "브랜치를 찾을 수 없습니다."));

        UUID messageId = UUID.randomUUID();
        ChatMessageEntity messageEntity = new ChatMessageEntity(messageId, sessionId, branchId, null, role);
        chatMessageRepository.save(messageEntity);

        // 첫 Revision 생성
        UUID revisionId = UUID.randomUUID();
        MessageRevisionEntity revisionEntity = new MessageRevisionEntity(revisionId, messageId, 1, content);
        messageRevisionRepository.save(revisionEntity);

        messageEntity.setActiveRevisionId(revisionId);
        chatMessageRepository.save(messageEntity);

        ChatMessage message = new ChatMessage(messageId, sessionId, branchId, null, role);
        message.setActiveRevisionId(revisionId);
        return message;
    }

    @Transactional(readOnly = true)
    public ChatMessage getMessage(UUID messageId) {
        ChatMessageEntity entity = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        ChatMessage message = new ChatMessage(entity.getMessageId(), entity.getSessionId(), entity.getBranchId(),
                entity.getSideThreadId(), entity.getRole());
        message.setActiveRevisionId(entity.getActiveRevisionId());
        message.setSelectedGenerationId(entity.getSelectedGenerationId());
        return message;
    }

    @Transactional(readOnly = true)
    public List<ChatMessage> getMessagesByBranch(UUID branchId) {
        return chatMessageRepository.findByBranchIdOrderByCreatedAtAsc(branchId)
                .stream()
                .map(entity -> {
                    ChatMessage message = new ChatMessage(entity.getMessageId(), entity.getSessionId(),
                            entity.getBranchId(), entity.getSideThreadId(), entity.getRole());
                    message.setActiveRevisionId(entity.getActiveRevisionId());
                    message.setSelectedGenerationId(entity.getSelectedGenerationId());
                    return message;
                })
                .collect(Collectors.toList());
    }

    public MessageRevision reviseMessage(UUID messageId, String newContent) {
        ChatMessageEntity messageEntity = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        // 이전 revision 번호 조회
        List<MessageRevisionEntity> revisions = messageRevisionRepository.findByMessageIdOrderByRevisionNoAsc(messageId);
        int nextRevisionNo = revisions.isEmpty() ? 1 : revisions.stream()
                .mapToInt(MessageRevisionEntity::getRevisionNo)
                .max()
                .orElse(0) + 1;

        UUID newRevisionId = UUID.randomUUID();
        MessageRevisionEntity newRevision = new MessageRevisionEntity(newRevisionId, messageId, nextRevisionNo, newContent);
        messageRevisionRepository.save(newRevision);

        messageEntity.setActiveRevisionId(newRevisionId);
        chatMessageRepository.save(messageEntity);

        return new MessageRevision(newRevisionId, messageId, nextRevisionNo, newContent);
    }

    public MessageGeneration generateAssistantResponse(UUID messageId, String responseContent) {
        ChatMessageEntity messageEntity = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        List<MessageGenerationEntity> generations = messageGenerationRepository.findByMessageIdOrderByGenerationNoAsc(messageId);
        int nextGenerationNo = generations.isEmpty() ? 1 : generations.stream()
                .mapToInt(MessageGenerationEntity::getGenerationNo)
                .max()
                .orElse(0) + 1;

        UUID generationId = UUID.randomUUID();
        MessageGenerationEntity generationEntity = new MessageGenerationEntity(generationId, messageId, nextGenerationNo, responseContent, true);

        // 이전 선택된 generation은 선택 해제
        messageGenerationRepository.findByMessageIdAndIsSelectedTrue(messageId).forEach(gen -> {
            gen.setSelected(false);
            messageGenerationRepository.save(gen);
        });

        messageGenerationRepository.save(generationEntity);
        messageEntity.setSelectedGenerationId(generationId);
        chatMessageRepository.save(messageEntity);

        return new MessageGeneration(generationId, messageId, nextGenerationNo, responseContent, true);
    }

    @Transactional(readOnly = true)
    public MessageRevision getActiveRevision(UUID messageId) {
        ChatMessageEntity messageEntity = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        MessageRevisionEntity revisionEntity = messageRevisionRepository.findById(messageEntity.getActiveRevisionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "리비전을 찾을 수 없습니다."));

        return new MessageRevision(revisionEntity.getRevisionId(), revisionEntity.getMessageId(),
                revisionEntity.getRevisionNo(), revisionEntity.getContent());
    }

    @Transactional(readOnly = true)
    public MessageGeneration getSelectedGeneration(UUID messageId) {
        ChatMessageEntity messageEntity = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));

        if (messageEntity.getSelectedGenerationId() == null) {
            return null;
        }

        MessageGenerationEntity generationEntity = messageGenerationRepository.findById(messageEntity.getSelectedGenerationId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "생성본을 찾을 수 없습니다."));

        return new MessageGeneration(generationEntity.getGenerationId(), generationEntity.getMessageId(),
                generationEntity.getGenerationNo(), generationEntity.getContent(), generationEntity.isSelected());
    }
}
