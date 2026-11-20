package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalysisResult;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.InsightCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.RelationCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.TopicCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicSummaryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.MemoryMath;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelationRules;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 닫힌 배치를 분석해서 주제·출현·관계·인사이트·근거를 저장한다 (명세 §20~33).
 * 분석 호출(LLM)은 트랜잭션 밖에서 하고, 결과 적용만 한 트랜잭션에서 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class MemoryAnalysisService {

    public static final String ANALYSIS_VERSION = "analysis-v1";

    /** 인사이트 근거의 출처 신뢰도. USER 발화만 근거로 쓰므로 1.0이다 (§30). */
    static final double USER_SOURCE_RELIABILITY = 1.0;
    /** 인사이트의 초기 신뢰도 (근거가 없을 때 MemoryMath.confidence(0,0)). */
    static final double INITIAL_CONFIDENCE = 0.5;
    /** 의미 판단으로 만든 관계의 신뢰도. 설계 기본값이다. */
    static final double JUDGMENT_CONFIDENCE = 0.8;

    private final MemoryStorePort store;
    private final ChatBatchRepositoryPort batches;
    private final ChatSessionRepositoryPort sessions;
    private final ChatMessageRepositoryPort messages;
    private final MemoryAnalyzerPort analyzer;
    private final TransactionTemplate transactionTemplate;
    private final TopicMatcher topicMatcher;
    private final TopicSummaryPort topicSummaries;
    private final TopicRefinementPort topicRefiner;
    private final BranchRelationAnalyzer branchRelations;

    /** 배치 하나를 분석하고 결과를 저장한다. 분석 호출이 실패하면 배치는 미분석 상태로 남는다. */
    public void analyzeBatch(UUID batchId) {
        ChatBatch batch = batches.findById(batchId)
                .orElseThrow(() -> new IllegalArgumentException("배치를 찾을 수 없습니다: " + batchId));
        if (batch.getStatus() != ChatBatchStatus.CLOSED) {
            throw new IllegalStateException("열려 있는 배치는 분석하지 않습니다: " + batchId);
        }

        List<AnalyzedMessage> input = loadInput(batch);
        AnalysisResult result = analyzer.analyze(input);
        // 의미 판단은 모델을 부르므로 트랜잭션 밖에서 한다
        Map<String, TopicMatcher.Decision> decisions = topicMatcher.decide(userIdOf(batch), result.topics());
        AtomicReference<Set<UUID>> touched = new AtomicReference<>(Set.of());
        transactionTemplate.executeWithoutResult(status -> touched.set(apply(batch, input, result, decisions)));
        // 요약 재구성은 모델을 부르므로 트랜잭션 밖에서 한다 (§39)
        refreshSummaries(touched.get());
        refineTopics(touched.get());
        branchRelations.analyze(batch.getSessionId(), batch.getBranchId(), batch.getSideThreadId(), touched.get());
        log.info("Batch analyzed: batchId={}, topics={}, insights={}, relations={}",
                batchId, result.topics().size(), result.insights().size(), result.relations().size());
    }

    /** 근거가 바뀐 뒤 인사이트의 신뢰도와 상태를 다시 계산한다 (§40 재계산). 대체·철회된 인사이트는 건드리지 않는다. */
    void recomputeInsight(UUID insightId) {
        store.findInsightById(insightId)
                .filter(insight -> insight.status() != InsightStatus.SUPERSEDED
                        && insight.status() != InsightStatus.RETRACTED)
                .ifPresent(insight -> refreshInsight(insight, LocalDateTime.now(), false));
    }

    // 배치 메시지를 순서대로, 활성 내용과 함께 읽는다. 빈 내용은 제외하되 인덱스는 유지하지 않는다.
    List<AnalyzedMessage> loadInput(ChatBatch batch) {
        List<AnalyzedMessage> input = new ArrayList<>();
        int index = 0;
        for (UUID messageId : batches.findMessageIds(batch.getBatchId())) {
            Optional<ChatMessage> message = messages.findById(messageId);
            if (message.isEmpty()) {
                continue;
            }
            Optional<String> content = activeContent(message.get());
            if (content.isEmpty() || content.get().isBlank()) {
                continue;
            }
            input.add(new AnalyzedMessage(index++, messageId, message.get().getRole() == ChatRole.USER, content.get()));
        }
        return input;
    }

    void apply(ChatBatch batch, List<AnalyzedMessage> input, AnalysisResult result) {
        apply(batch, input, result, Map.of());
    }

    /** 이번 배치가 건드린 주제 id들을 돌려준다. */
    Set<UUID> apply(ChatBatch batch, List<AnalyzedMessage> input, AnalysisResult result,
                    Map<String, TopicMatcher.Decision> decisions) {
        UUID userId = userIdOf(batch);
        Map<Integer, AnalyzedMessage> byIndex = input.stream()
                .collect(Collectors.toMap(AnalyzedMessage::index, m -> m));

        Map<String, UserTopic> topicsByTitle = applyTopics(batch, userId, byIndex, result.topics(), decisions);
        applyInsights(batch, byIndex, result.insights());
        applyRelations(batch, userId, topicsByTitle, result.relations());

        if (result.batchSummary() != null && !result.batchSummary().isBlank()) {
            batches.saveBatchSummary(batch.getBatchId(), result.batchSummary());
        }
        batches.saveAnalysisVersion(batch.getBatchId(), ANALYSIS_VERSION);
        return topicsByTitle.values().stream().map(UserTopic::topicId).collect(Collectors.toSet());
    }

    /**
     * 주제 요약을 모든 출현 요약에서 다시 만든다 (§39 Full Rebuild). 모델이 실패하면 기존 요약을 그대로 둔다.
     * 출현 요약이 없는 주제는 건드리지 않는다.
     */
    void refreshSummaries(Set<UUID> topicIds) {
        for (UUID topicId : topicIds) {
            Optional<UserTopic> topic = store.findTopic(topicId);
            if (topic.isEmpty()) {
                continue;
            }
            List<String> summaries = store.findOccurrencesByTopic(topicId).stream()
                    .map(TopicOccurrence::localSummary)
                    .filter(text -> text != null && !text.isBlank())
                    .toList();
            if (summaries.isEmpty()) {
                continue;
            }
            try {
                String rebuilt = topicSummaries.summarize(topic.get().title(), summaries);
                if (rebuilt != null && !rebuilt.isBlank()) {
                    UserTopic t = topic.get();
                    store.saveTopic(new UserTopic(t.topicId(), t.userId(), t.title(), rebuilt, t.status(),
                            t.mergedIntoTopicId(), t.analysisVersion(), t.firstObservedAt(), t.lastObservedAt(),
                            t.createdAt(), LocalDateTime.now()));
                }
            } catch (RuntimeException e) {
                log.warn("Topic summary rebuild failed, keeping previous summary: topicId={}, reason={}", topicId, e.getMessage());
            }
        }
    }

    /** 출현 2개 이상인 주제만 흐름 판단을 받는다. 판단 기준은 개수가 아니라 흐름이다 (§37). */
    static final int MIN_OCCURRENCES_TO_JUDGE = 2;

    /**
     * 흐름이 뚜렷이 다르면 하위 주제를 만든다. 부모 주제는 유지한다 (§37).
     * 하위 주제는 SUBTOPIC으로 부모에 연결하고, 맡은 출현의 메시지 주제 연결을 하위로 옮긴다.
     */
    void refineTopics(Set<UUID> topicIds) {
        LocalDateTime now = LocalDateTime.now();
        for (UUID parentId : topicIds) {
            UserTopic parent = store.findTopic(parentId).filter(t -> t.status() == TopicStatus.ACTIVE).orElse(null);
            if (parent == null) {
                continue;
            }
            List<TopicOccurrence> occurrences = store.findOccurrencesByTopic(parentId).stream()
                    .filter(o -> o.localSummary() != null && !o.localSummary().isBlank())
                    .sorted(Comparator.comparing(TopicOccurrence::firstObservedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            if (occurrences.size() < MIN_OCCURRENCES_TO_JUDGE) {
                continue;
            }
            TopicRefinementPort.Decision decision;
            try {
                decision = topicRefiner.refine(parent.title(),
                        occurrences.stream().map(TopicOccurrence::localSummary).toList());
            } catch (RuntimeException e) {
                log.warn("Topic refinement failed, keeping topic whole: topicId={}, reason={}", parentId, e.getMessage());
                continue;
            }
            if (!decision.split()) {
                continue;
            }
            for (TopicRefinementPort.Subtopic subtopic : decision.subtopics()) {
                UUID childId = subtopicFor(parent, subtopic, now);
                if (childId == null || childId.equals(parentId)) {
                    continue;
                }
                saveRelationIfValid(parent.userId(), childId, parentId, RelationType.SUBTOPIC,
                        JUDGMENT_CONFIDENCE, "흐름 분리: 하위 주제", now);
                for (int index : subtopic.occurrenceIndexes()) {
                    relinkMessages(occurrences.get(index), parentId, childId);
                }
            }
            log.info("Topic split into subtopics: parentId={}, subtopics={}", parentId, decision.subtopics().size());
        }
    }

    // 같은 제목의 활성 주제가 있으면 재사용하고, 없으면 새로 만든다
    private UUID subtopicFor(UserTopic parent, TopicRefinementPort.Subtopic subtopic, LocalDateTime now) {
        String key = normalize(subtopic.title());
        if (key.isEmpty()) {
            return null;
        }
        return store.findActiveTopicByTitle(parent.userId(), key).map(UserTopic::topicId)
                .orElseGet(() -> store.saveTopic(new UserTopic(UUID.randomUUID(), parent.userId(),
                        subtopic.title(), subtopic.summary(), TopicStatus.ACTIVE, null, ANALYSIS_VERSION,
                        now, now, now, now)).topicId());
    }

    // 출현이 속한 배치의 메시지 중 부모에 연결된 것을 하위에도 연결한다
    private void relinkMessages(TopicOccurrence occurrence, UUID parentId, UUID childId) {
        for (UUID batchId : store.findBatchIdsByOccurrence(occurrence.occurrenceId())) {
            for (UUID messageId : batches.findMessageIds(batchId)) {
                if (store.findTopicIdsByMessage(messageId).contains(parentId)) {
                    store.linkMessageTopic(messageId, childId, 1.0);
                }
            }
        }
    }

    private Map<String, UserTopic> applyTopics(ChatBatch batch, UUID userId, Map<Integer, AnalyzedMessage> byIndex,
                                               List<TopicCandidate> candidates,
                                               Map<String, TopicMatcher.Decision> decisions) {
        Map<String, UserTopic> byTitle = new HashMap<>();
        Set<UUID> occurredTopics = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        for (TopicCandidate candidate : candidates) {
            String key = normalize(candidate.title());
            if (key.isEmpty()) {
                continue;
            }
            UserTopic topic = byTitle.get(key);
            if (topic == null) {
                topic = resolveTopic(batch, userId, candidate, key, decisions.get(key), now);
                byTitle.put(key, topic);
            }
            for (Integer index : candidate.messageIndexes()) {
                AnalyzedMessage message = byIndex.get(index);
                if (message != null) {
                    store.linkMessageTopic(message.messageId(), topic.topicId(), 1.0);
                }
            }
            // 같은 배치에서 같은 주제는 출현을 한 번만 만든다
            if (occurredTopics.add(topic.topicId())) {
                TopicOccurrence occurrence = store.saveOccurrence(new TopicOccurrence(UUID.randomUUID(),
                        topic.topicId(), batch.getSessionId(), batch.getBranchId(), batch.getSideThreadId(),
                        candidate.summary(), 1.0, batch.getCreatedAt(), batch.getUpdatedAt(), ANALYSIS_VERSION));
                store.linkOccurrenceBatch(occurrence.occurrenceId(), batch.getBatchId(), 1.0);
            }
        }
        return byTitle;
    }

    // 제목이 같은 활성 주제 → 의미 판단이 SAME인 주제 → 새 주제 순서로 정한다. 새 주제는 판단에 따라 연결한다.
    private UserTopic resolveTopic(ChatBatch batch, UUID userId, TopicCandidate candidate, String key,
                                   TopicMatcher.Decision decision, LocalDateTime now) {
        Optional<UserTopic> exact = store.findActiveTopicByTitle(userId, key);
        if (exact.isPresent()) {
            return exact.get();
        }
        if (decision != null && decision.judgment() == TopicJudgment.SAME && decision.topicId() != null) {
            Optional<UserTopic> same = store.findTopic(decision.topicId())
                    .filter(t -> t.userId().equals(userId) && t.status() == TopicStatus.ACTIVE);
            if (same.isPresent()) {
                return same.get();
            }
        }
        UserTopic created = store.saveTopic(new UserTopic(UUID.randomUUID(), userId,
                candidate.title().strip(), candidate.summary(), TopicStatus.ACTIVE, null,
                ANALYSIS_VERSION, batch.getCreatedAt(), batch.getUpdatedAt(), now, now));
        if (decision != null) {
            if (decision.embedding() != null) {
                topicMatcher.recordEmbedding(created.topicId(), decision.embedding());
            }
            if (decision.topicId() != null) {
                linkSemantically(userId, created.topicId(), decision.topicId(), decision.judgment(), now);
            }
        }
        return created;
    }

    // §36: CHILD_OF는 새 주제가 하위(from), PARENT_OF는 기존 주제가 하위(from)다. RELATED는 대칭 관계다.
    private void linkSemantically(UUID userId, UUID newTopicId, UUID otherTopicId, TopicJudgment judgment,
                                  LocalDateTime now) {
        switch (judgment) {
            case CHILD_OF -> saveRelationIfValid(userId, newTopicId, otherTopicId, RelationType.SUBTOPIC,
                    JUDGMENT_CONFIDENCE, "의미 판단: 하위 주제", now);
            case PARENT_OF -> saveRelationIfValid(userId, otherTopicId, newTopicId, RelationType.SUBTOPIC,
                    JUDGMENT_CONFIDENCE, "의미 판단: 상위 주제", now);
            case RELATED -> saveRelationIfValid(userId, newTopicId, otherTopicId, RelationType.RELATED,
                    JUDGMENT_CONFIDENCE, "의미 판단: 연관", now);
            default -> {
                // SAME과 DISTINCT는 관계를 만들지 않는다
            }
        }
    }

    private void applyInsights(ChatBatch batch, Map<Integer, AnalyzedMessage> byIndex, List<InsightCandidate> candidates) {
        LocalDateTime now = LocalDateTime.now();
        for (InsightCandidate candidate : candidates) {
            AnalyzedMessage source = byIndex.get(candidate.messageIndex());
            // §30: Assistant 발화는 사용자 성향의 근거가 아니다
            if (source == null || !source.fromUser()) {
                log.debug("Insight skipped: no user message at index {}", candidate.messageIndex());
                continue;
            }
            String content = normalizeSpaces(candidate.content());
            if (content.isEmpty()) {
                continue;
            }
            UUID userId = userIdOf(batch);
            UserInsight insight = store.findInsight(userId, candidate.type(), content)
                    .orElseGet(() -> store.saveInsight(new UserInsight(UUID.randomUUID(), userId, candidate.type(),
                            content, INITIAL_CONFIDENCE, 0, InsightStatus.ACTIVE, ANALYSIS_VERSION,
                            batch.getCreatedAt(), batch.getCreatedAt(), now, now)));
            // §34: 사용자가 대체하거나 철회한 기억은 AI 추론으로 되살리지 않는다
            if (insight.status() == InsightStatus.SUPERSEDED || insight.status() == InsightStatus.RETRACTED) {
                log.debug("Insight skipped: user superseded or retracted it");
                continue;
            }

            // §29: 같은 배치(사건)의 반복 표현은 독립 근거가 아니다
            UUID group = batch.getBatchId();
            int prior = Math.toIntExact(store.countEvidenceInGroup(insight.insightId(), group));
            double weight = MemoryMath.evidenceWeight(USER_SOURCE_RELIABILITY, candidate.explicitness(),
                    MemoryMath.independenceFactor(prior));
            // §27: 근거의 출처는 메시지 하나다(DB CHECK: 출처는 정확히 하나). 배치는 독립 그룹으로만 쓴다.
            store.saveEvidence(new InsightEvidence(UUID.randomUUID(), insight.insightId(), source.messageId(),
                    null, candidate.polarity(), USER_SOURCE_RELIABILITY,
                    clamp01(candidate.explicitness()), group, weight, now, null));

            refreshInsight(insight, now, candidate.polarity() == EvidencePolarity.SUPPORT);
        }
    }

    // §31·§33: 근거 전체로 신뢰도, 상태, 안정성을 다시 계산한다.
    // §34: 사용자 진술이 있으면 AI 추론의 반대 근거는 신뢰도와 상태를 바꾸지 못한다.
    private void refreshInsight(UserInsight insight, LocalDateTime now, boolean reinforced) {
        List<InsightEvidence> evidence = store.findEvidence(insight.insightId());
        boolean userStated = evidence.stream().anyMatch(item -> item.userStatementKind() != null);
        double support = 0;
        double oppose = 0;
        int supportCount = 0;
        Set<UUID> supportSessions = new HashSet<>();
        for (InsightEvidence item : evidence) {
            if (item.polarity() == EvidencePolarity.SUPPORT) {
                support += item.weight();
                supportCount++;
                if (item.messageId() != null) {
                    messages.findById(item.messageId()).ifPresent(message -> supportSessions.add(message.getSessionId()));
                }
            } else if (item.userStatementKind() != null || !userStated) {
                oppose += item.weight();
            }
        }
        double confidence = MemoryMath.confidence(support, oppose);
        if (userStated) {
            confidence = Math.max(confidence, MemoryMath.USER_STATED_CONFIDENCE);
        }
        store.saveInsight(new UserInsight(insight.insightId(), insight.userId(), insight.insightType(),
                insight.content(), confidence,
                MemoryMath.stability(supportCount, supportSessions.size()),
                MemoryMath.statusFor(support, oppose), ANALYSIS_VERSION, insight.firstObservedAt(),
                reinforced ? now : insight.lastReinforcedAt(), insight.createdAt(), now));
    }

    private void applyRelations(ChatBatch batch, UUID userId, Map<String, UserTopic> topicsByTitle,
                                List<RelationCandidate> candidates) {
        LocalDateTime now = LocalDateTime.now();
        for (RelationCandidate candidate : candidates) {
            Optional<UserTopic> from = resolveTopic(userId, topicsByTitle, candidate.fromTitle());
            Optional<UserTopic> to = resolveTopic(userId, topicsByTitle, candidate.toTitle());
            if (from.isEmpty() || to.isEmpty() || from.get().topicId().equals(to.get().topicId())) {
                continue;
            }
            saveRelationIfValid(userId, from.get().topicId(), to.get().topicId(), candidate.type(),
                    clamp01(candidate.confidence()), candidate.summary(), now);
        }
    }

    // 같은 관계가 있거나 SUBTOPIC 순환이 생기면 저장하지 않는다.
    private void saveRelationIfValid(UUID userId, UUID from, UUID to, RelationType type, double confidence,
                                     String summary, LocalDateTime now) {
        if (from.equals(to)) {
            return;
        }
        TopicRelationRules.Edge edge = TopicRelationRules.canonical(from, to, type);
        if (store.findRelation(edge.from(), edge.to(), type).isPresent()) {
            return;
        }
        if (type == RelationType.SUBTOPIC && TopicRelationRules.wouldCreateSubtopicCycle(
                store.findSubtopicRelations(userId).stream()
                        .map(r -> new TopicRelationRules.Edge(r.fromTopicId(), r.toTopicId(), RelationType.SUBTOPIC))
                        .toList(),
                edge.from(), edge.to())) {
            log.debug("SUBTOPIC relation skipped: would create a cycle");
            return;
        }
        store.saveRelation(new TopicRelation(UUID.randomUUID(), edge.from(), edge.to(), type, confidence, summary,
                ANALYSIS_VERSION, now));
    }

    private Optional<UserTopic> resolveTopic(UUID userId, Map<String, UserTopic> topicsByTitle, String title) {
        String key = normalize(title);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        UserTopic local = topicsByTitle.get(key);
        return local != null ? Optional.of(local) : store.findActiveTopicByTitle(userId, key);
    }

    private UUID userIdOf(ChatBatch batch) {
        return sessions.findById(batch.getSessionId())
                .map(ChatSession::getUserId)
                .orElseThrow(() -> new IllegalStateException("배치의 세션을 찾을 수 없습니다: " + batch.getBatchId()));
    }

    private Optional<String> activeContent(ChatMessage message) {
        if (message.getActiveRevisionId() == null) {
            return Optional.empty();
        }
        return messages.findRevisionById(message.getActiveRevisionId())
                .filter(revision -> revision.getMessageId().equals(message.getMessageId()))
                .map(MessageRevision::getContent);
    }

    static String normalize(String value) {
        return normalizeSpaces(value).toLowerCase(Locale.ROOT);
    }

    static String normalizeSpaces(String value) {
        return value == null ? "" : value.strip().replaceAll("\\s+", " ");
    }

    static double clamp01(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}
