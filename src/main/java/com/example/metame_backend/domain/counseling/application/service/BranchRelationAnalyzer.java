package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort;
import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort.Judgment;
import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 브랜치 관계 분석 (명세 §9).
 * 1단계 구조 신호: 사용자가 만든 브랜치라는 사실은 이미 있다. 같은 세션의 다른 브랜치가 같은 주제를 다룰 때만 본다.
 * 2단계 내용 판단: 두 브랜치의 최근 사용자 발화를 보내 관계를 고른다. 탐색 확장은 저장하지 않는다.
 *
 * 메인 흐름(사이드 스레드가 아닌 배치)에서만 본다. 한 배치에서 판단하는 쌍은 최대 2개다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class BranchRelationAnalyzer {

    static final int MAX_PAIRS_PER_BATCH = 2;
    static final int EXCERPT_MESSAGES = 6;

    private final MemoryStorePort store;
    private final ChatMessageRepositoryPort messages;
    private final BranchRelationJudgePort judge;
    private final BranchRelationStorePort relations;

    public void analyze(UUID sessionId, UUID branchId, UUID sideThreadId, Set<UUID> topicIds) {
        if (branchId == null || sideThreadId != null) {
            return;
        }
        int judged = 0;
        Set<UUID> seenPairs = new HashSet<>();
        for (UUID topicId : topicIds) {
            for (UUID otherBranch : otherBranchesWithTopic(sessionId, branchId, topicId)) {
                if (judged >= MAX_PAIRS_PER_BATCH) {
                    return;
                }
                if (!seenPairs.add(otherBranch)) {
                    continue;
                }
                String excerptA = excerpt(branchId);
                String excerptB = excerpt(otherBranch);
                if (excerptA.isEmpty() || excerptB.isEmpty()) {
                    continue;
                }
                String title = store.findTopic(topicId).map(UserTopic::title).orElse("");
                Judgment judgment = judgeSafely(title, excerptA, excerptB);
                judged++;
                if (judgment.type().isStored()) {
                    relations.save(BranchRelation.canonical(UUID.randomUUID(), sessionId, branchId, otherBranch, topicId,
                            judgment.type(), judgment.confidence(), judgment.summary(),
                            MemoryAnalysisService.ANALYSIS_VERSION, LocalDateTime.now()));
                }
            }
        }
    }

    // 같은 세션에서 같은 주제를 다른 브랜치가 다룬 출현의 브랜치들 (메인 흐름만)
    private List<UUID> otherBranchesWithTopic(UUID sessionId, UUID branchId, UUID topicId) {
        return store.findOccurrencesByTopic(topicId).stream()
                .filter(o -> sessionId.equals(o.sessionId()) && o.sideThreadId() == null)
                .map(TopicOccurrence::branchId)
                .filter(b -> b != null && !b.equals(branchId))
                .distinct()
                .toList();
    }

    // 브랜치가 직접 쓴 최근 사용자 발화. 상위 브랜치에서 물려받은 메시지는 제외한다.
    String excerpt(UUID branchId) {
        List<ChatMessage> own = messages.findByBranchId(branchId).stream()
                .filter(m -> m.getRole() == ChatRole.USER && m.getSideThreadId() == null)
                .sorted(Comparator.comparing(ChatMessage::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        List<ChatMessage> recent = own.subList(Math.max(0, own.size() - EXCERPT_MESSAGES), own.size());
        List<String> lines = new ArrayList<>();
        for (ChatMessage message : recent) {
            activeContent(message).filter(text -> !text.isBlank()).ifPresent(text -> lines.add("- " + text.strip()));
        }
        return lines.stream().collect(Collectors.joining("\n"));
    }

    private Optional<String> activeContent(ChatMessage message) {
        if (message.getActiveRevisionId() == null) {
            return Optional.empty();
        }
        return messages.findRevisionById(message.getActiveRevisionId())
                .filter(revision -> revision.getMessageId().equals(message.getMessageId()))
                .map(MessageRevision::getContent);
    }

    private Judgment judgeSafely(String title, String a, String b) {
        try {
            return judge.judge(title, a, b);
        } catch (RuntimeException e) {
            log.warn("Branch relation judgment failed, skipping pair: {}", e.getMessage());
            return Judgment.NONE;
        }
    }
}
