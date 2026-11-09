package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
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
import java.util.stream.Stream;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatMessageService implements SendChatMessageUseCase {

    private final ChatMessageRepositoryPort chatMessageRepository;
    private final ChatBranchRepositoryPort chatBranchRepository;
    private final GetChatSessionUseCase getChatSessionUseCase;
    private final OutboxPort outbox;

    @Override
    @Transactional
    public ChatMessageResult sendMessage(UUID userId, UUID sessionId, UUID branchId, ChatRole role, String content) {
        requireOwnedBranch(userId, sessionId, branchId);
        return persistMessage(sessionId, branchId, null, role, CounselingLimits.requireValidContent(content));
    }

    @Override
    @Transactional
    public ChatMessageResult saveToThread(UUID userId, UUID sessionId, UUID branchId, UUID sideThreadId,
                                          ChatRole role, String content) {
        requireOwnedBranch(userId, sessionId, branchId);
        return persistMessage(sessionId, branchId, sideThreadId, role, CounselingLimits.requireValidContent(content));
    }

    private ChatMessageResult persistMessage(UUID sessionId, UUID branchId, UUID sideThreadId,
                                             ChatRole role, String content) {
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
                .sideThreadId(sideThreadId)
                .role(role)
                .activeRevisionId(revisionId)
                .createdAt(LocalDateTime.now())
                .build();

        ChatMessage saved = chatMessageRepository.save(message);
        chatMessageRepository.saveRevision(revision);
        // 배치 소속은 같은 트랜잭션의 아웃박스 이벤트로 남기고, OutboxPublisher가 순서대로 정한다 (§85)
        outbox.append(new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, messageId,
                new MessagePersistedPayload(sessionId, branchId, sideThreadId, saved.getCreatedAt()).toJson(),
                LocalDateTime.now()));

        log.info("Chat message created: messageId={}, role={}, sideThreadId={}", messageId, role, sideThreadId);
        return new ChatMessageResult(saved, revision.getContent());
    }

    @Override
    @Transactional
    public ChatMessageResult reviseMessage(UUID userId, UUID sessionId, UUID messageId, String newContent) {
        CounselingLimits.requireValidContent(newContent);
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
    public ChatMessageResult getMessage(UUID userId, UUID sessionId, UUID messageId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        ChatMessage message = chatMessageRepository.findById(messageId)
                .filter(m -> m.getSessionId().equals(sessionId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));
        requireOwnedBranch(userId, sessionId, message.getBranchId());
        return toActiveContent(List.of(message)).get(0);
    }

    @Override
    public List<ChatMessageResult> listBranchMessages(UUID userId, UUID sessionId, UUID branchId) {
        requireOwnedBranch(userId, sessionId, branchId);
        List<ChatMessage> messages = collectBranchPath(branchId);
        if (messages.stream().anyMatch(message -> !message.getSessionId().equals(sessionId))) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return toActiveContent(messages);
    }

    @Override
    public List<ChatMessageResult> listThreadMessages(UUID userId, UUID sessionId, UUID sideThreadId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        List<ChatMessage> messages = chatMessageRepository.findBySideThreadId(sideThreadId);
        if (messages.stream().anyMatch(message -> !message.getSessionId().equals(sessionId))) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return toActiveContent(messages);
    }

    // 사이드 스레드·임시 채팅의 문맥: 브랜치 경로 중 anchor 메시지까지 (anchor 이후 메시지는 의미 분석에 쓰지 않는다)
    @Override
    public List<ChatMessageResult> listContextUntil(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId) {
        requireOwnedBranch(userId, sessionId, branchId);
        List<ChatMessage> path = collectBranchPath(branchId);
        int anchorIndex = indexOfMessage(path, anchorMessageId);
        if (anchorIndex < 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "기준 메시지를 이 브랜치에서 찾을 수 없습니다.");
        }
        return toActiveContent(path.subList(0, anchorIndex + 1));
    }

    // 활성 Generation(선택된 경우) 또는 활성 Revision의 내용을 붙인다. 일괄 조회로 메시지마다 쿼리가 나가지 않게 한다.
    private List<ChatMessageResult> toActiveContent(List<ChatMessage> messages) {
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

    private static int indexOfMessage(List<ChatMessage> messages, UUID messageId) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).getMessageId().equals(messageId)) {
                return i;
            }
        }
        return -1;
    }

    // 브랜치의 대화 경로: 부모 브랜치를 fork 지점까지 따라간 메시지 + 이 브랜치의 메시지 (사이드 스레드 메시지 제외)
    private List<ChatMessage> collectBranchPath(UUID branchId) {
        var branch = chatBranchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        List<ChatMessage> own = chatMessageRepository.findByBranchId(branchId).stream()
                .filter(message -> message.getSideThreadId() == null)
                .toList();
        if (branch.getParentBranchId() == null) {
            return own;
        }

        List<ChatMessage> parentPath = collectBranchPath(branch.getParentBranchId());
        int forkIndex = indexOfMessage(parentPath, branch.getForkMessageId());
        if (forkIndex < 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "분기 지점 메시지를 찾을 수 없습니다.");
        }
        return Stream.concat(
                parentPath.subList(0, forkIndex + 1).stream(),
                own.stream()).toList();
    }

    private ChatMessage findOwnedMessage(UUID sessionId, UUID messageId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));
        if (!message.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return message;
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
