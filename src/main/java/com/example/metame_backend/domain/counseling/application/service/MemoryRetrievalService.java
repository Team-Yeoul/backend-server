package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.QueryTypePort;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.MemoryMath;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 검색 점수 R = w1·유사도 + w2·그래프 + w3·신뢰도 + w4·현재성 + w5·질문 유형 적합도 + w6·근거 품질 (§44).
 * 선택은 MMR 방식으로 한다: λ·관련도 - (1-λ)·이미 고른 기억과의 유사도 (§46).
 *
 * 한계: 유사도는 문자 두 글자 조각의 겹침이다(임베딩 아님). 그래프 점수는 근거 메시지의 주제가 빔 탐색으로 얼마나 활성화됐는지다.
 * 사용자 진술 근거에는 메시지가 없으므로 그래프 점수가 없다.
 * 가중치와 λ는 설계 기본값이다. 문헌 근거가 없으므로 §89 평가로 조정해야 한다.
 */
@Service
@Transactional(readOnly = true)
public class MemoryRetrievalService implements MemoryRetrievalUseCase {

    /** 검색 점수 가중치 (§44). 기본값은 {@link #DEFAULT_WEIGHTS}. */
    public record Weights(double similarity, double graph, double confidence, double currentness,
                          double affinity, double evidence) {}

    public static final Weights DEFAULT_WEIGHTS = new Weights(0.35, 0.10, 0.20, 0.20, 0.10, 0.05);
    static final double MMR_LAMBDA = 0.7;
    static final int BEAM_WIDTH = 5;
    static final int MAX_HOPS = 2;
    static final double HOP_DECAY = 0.5;

    private final MemoryStorePort store;
    private final Weights weights;
    private final QueryTypePort queryTypes;

    @Autowired
    public MemoryRetrievalService(MemoryStorePort store, QueryTypePort queryTypes) {
        this(store, DEFAULT_WEIGHTS, queryTypes);
    }

    /** 가중치를 바꿔 평가할 때 쓴다. 운영 경로는 기본 가중치 생성자를 쓴다. */
    MemoryRetrievalService(MemoryStorePort store, Weights weights, QueryTypePort queryTypes) {
        this.store = store;
        this.weights = weights;
        this.queryTypes = queryTypes;
    }

    static final double W_SAME_SIDE_THREAD = 0.10;

    @Override
    public RetrievalResult search(UUID userId, String query, UUID sideThreadId, int limit) {
        if (limit <= 0 || query == null || query.isBlank()) {
            return new RetrievalResult(QueryType.OPEN_CONVERSATION, List.of());
        }
        QueryType queryType = queryTypes.classify(query);
        LocalDateTime now = LocalDateTime.now();
        Map<UUID, Double> activation = activate(store.findActiveTopics(userId), store.findRelationsByUser(userId), query);
        List<Candidate> candidates = new ArrayList<>();
        for (UserInsight insight : store.findInsightsByUser(userId)) {
            if (insight.status() != InsightStatus.ACTIVE && insight.status() != InsightStatus.CONTESTED) {
                continue;
            }
            double similarity = similarity(query, insight.content());
            // 질문과 겹치는 단서가 없으면 일반 대화 질문에서만 후보가 된다
            double graph = graphScore(insight, activation);
            if (similarity == 0 && graph == 0 && queryType != QueryType.SELF_UNDERSTANDING
                    && queryType != QueryType.OPEN_CONVERSATION) {
                continue;
            }
            double affinity = sideThreadId != null && store.findSideThreadIdsOfInsight(insight.insightId()).contains(sideThreadId)
                    ? W_SAME_SIDE_THREAD : 0;
            candidates.add(new Candidate(insight, similarity, score(insight, similarity, graph, queryType, now) + affinity));
        }
        return new RetrievalResult(queryType, select(candidates, limit));
    }

    double score(UserInsight insight, double similarity, double graph, QueryType queryType, LocalDateTime now) {
        LocalDateTime anchor = insight.lastReinforcedAt() != null ? insight.lastReinforcedAt() : insight.createdAt();
        double ageDays = Duration.between(anchor, now).toMinutes() / 1440.0;
        double currentness = MemoryMath.currentness(ageDays);
        double evidenceQuality = Math.min(1.0, (double) store.findEvidence(insight.insightId()).size()
                / MemoryMath.PERSISTENCE_SATURATION);
        return weights.similarity() * similarity
                + weights.graph() * graph
                + weights.confidence() * insight.confidence()
                + weights.currentness() * currentness
                + weights.affinity() * affinity(queryType, insight.insightType())
                + weights.evidence() * evidenceQuality;
    }

    /** 인사이트의 근거 메시지가 속한 주제들 중 가장 강하게 활성화된 값 (§44 그래프 관련도). */
    private double graphScore(UserInsight insight, Map<UUID, Double> activation) {
        if (activation.isEmpty()) {
            return 0;
        }
        double best = 0;
        for (InsightEvidence evidence : store.findEvidence(insight.insightId())) {
            if (evidence.messageId() == null) {
                continue;
            }
            for (UUID topicId : store.findTopicIdsByMessage(evidence.messageId())) {
                best = Math.max(best, activation.getOrDefault(topicId, 0.0));
            }
        }
        return best;
    }

    /**
     * 질문과 제목이 겹치는 주제에서 시작해 관계를 따라 퍼지는 빔 탐색 (§45).
     * 매 단계 상위 BEAM_WIDTH개만 이어가고, 방문한 주제는 다시 넣지 않는다. 한 단계 갈 때마다 HOP_DECAY를 곱한다.
     * 관계의 방향은 무시한다. 방향이 의미를 바꾸는지는 §89 평가로 확인해야 한다.
     */
    static Map<UUID, Double> activate(List<UserTopic> topics, List<TopicRelation> relations, String query) {
        Map<UUID, Double> seeds = new HashMap<>();
        for (UserTopic topic : topics) {
            double sim = similarity(query, topic.title());
            if (sim > 0) {
                seeds.put(topic.topicId(), sim);
            }
        }
        Map<UUID, Double> beam = top(seeds);
        Map<UUID, Double> activation = new HashMap<>(beam);
        Set<UUID> visited = new HashSet<>(beam.keySet());
        Map<UUID, List<UUID>> adjacency = adjacency(relations);
        for (int hop = 1; hop <= MAX_HOPS && !beam.isEmpty(); hop++) {
            Map<UUID, Double> next = new HashMap<>();
            for (Map.Entry<UUID, Double> entry : beam.entrySet()) {
                for (UUID neighbor : adjacency.getOrDefault(entry.getKey(), List.of())) {
                    if (!visited.contains(neighbor)) {
                        next.merge(neighbor, entry.getValue() * HOP_DECAY, Math::max);
                    }
                }
            }
            beam = top(next);
            visited.addAll(beam.keySet());
            beam.forEach((id, value) -> activation.merge(id, value, Math::max));
        }
        return activation;
    }

    private static Map<UUID, Double> top(Map<UUID, Double> scores) {
        Map<UUID, Double> kept = new LinkedHashMap<>();
        scores.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                .limit(BEAM_WIDTH)
                .forEach(e -> kept.put(e.getKey(), e.getValue()));
        return kept;
    }

    private static Map<UUID, List<UUID>> adjacency(List<TopicRelation> relations) {
        Map<UUID, List<UUID>> adjacency = new HashMap<>();
        for (TopicRelation relation : relations) {
            adjacency.computeIfAbsent(relation.fromTopicId(), k -> new ArrayList<>()).add(relation.toTopicId());
            adjacency.computeIfAbsent(relation.toTopicId(), k -> new ArrayList<>()).add(relation.fromTopicId());
        }
        return adjacency;
    }

    /** 질문 유형과 기억 종류가 잘 맞는지 (§43 유형별 선호). 0~1. */
    static double affinity(QueryType queryType, InsightType type) {
        return switch (queryType) {
            case SELF_UNDERSTANDING -> type == InsightType.VALUE || type == InsightType.PREFERENCE
                    || type == InsightType.PATTERN ? 1.0 : 0.5;
            case CURRENT_STATE -> type == InsightType.UNCERTAINTY || type == InsightType.CHANGE
                    || type == InsightType.AMBIVALENCE ? 1.0 : 0.5;
            case EXACT_RECALL -> type == InsightType.FACT ? 1.0 : 0.3;
            case RELATION_REASONING -> type == InsightType.PATTERN || type == InsightType.CHANGE ? 1.0 : 0.5;
            case OPEN_CONVERSATION -> 0.5;
        };
    }

    /** MMR 선택 (§46). */
    private List<RetrievedMemory> select(List<Candidate> candidates, int limit) {
        List<Candidate> remaining = new ArrayList<>(candidates);
        List<Candidate> chosen = new ArrayList<>();
        while (chosen.size() < limit && !remaining.isEmpty()) {
            Candidate best = null;
            double bestValue = Double.NEGATIVE_INFINITY;
            for (Candidate c : remaining) {
                double redundancy = 0;
                for (Candidate picked : chosen) {
                    redundancy = Math.max(redundancy, bigramOverlap(c.insight().content(), picked.insight().content()));
                }
                double value = MMR_LAMBDA * c.score() - (1 - MMR_LAMBDA) * redundancy;
                if (value > bestValue) {
                    bestValue = value;
                    best = c;
                }
            }
            chosen.add(best);
            remaining.remove(best);
        }
        return chosen.stream()
                .map(c -> new RetrievedMemory(c.insight().content(), c.insight().insightType(),
                        c.insight().confidence(), c.score()))
                .toList();
    }

    static double similarity(String query, String content) {
        return bigramOverlap(query, content);
    }

    /** 문자 두 글자 조각의 Jaccard 유사도. 띄어쓰기와 대소문자는 무시한다. */
    static double bigramOverlap(String a, String b) {
        Set<String> left = bigrams(a);
        Set<String> right = bigrams(b);
        if (left.isEmpty() || right.isEmpty()) {
            return 0;
        }
        Set<String> intersection = new HashSet<>(left);
        intersection.retainAll(right);
        Set<String> union = new HashSet<>(left);
        union.addAll(right);
        return (double) intersection.size() / union.size();
    }

    static Set<String> bigrams(String text) {
        String compact = text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
        Set<String> grams = new HashSet<>();
        for (int i = 0; i + 1 < compact.length(); i++) {
            grams.add(compact.substring(i, i + 2));
        }
        return grams;
    }

    private record Candidate(UserInsight insight, double similarity, double score) {}
}
