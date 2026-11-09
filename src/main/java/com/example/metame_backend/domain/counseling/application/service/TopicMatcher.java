package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.TopicCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicJudgePort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicJudgePort.TopicText;
import com.example.metame_backend.domain.counseling.application.port.out.TopicVectorStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicVectorStorePort.NearTopic;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 새 주제 후보를 기존 주제와 비교한다 (명세 §36).
 *
 * 순서: 같은 제목이 있으면 판단하지 않는다 → 후보를 임베딩한다 → 가까운 기존 주제 K개를 찾는다 →
 * 유사도가 임계값 이상인 것만 의미 판단을 부른다. 판단이 SAME, CHILD_OF, PARENT_OF, RELATED 중 하나면 그 주제와 연결한다.
 *
 * 모델 호출(임베딩과 판단)을 하므로 트랜잭션 밖에서 호출한다. 실패하면 DISTINCT로 두어 새 주제로 저장한다.
 * 임계값 0.25(라이브 측정 기반)와 K=3은 조정 대상이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class TopicMatcher {

    // 라이브 측정(Titan V2, 2026-11-09, 8쌍): 같은 주제 0.42~0.55, 하위 0.26, 연관 0.31, 상위 0.14, 무관 -0.00~0.10.
    // 0.80은 측정된 어떤 쌍도 넘지 못해 판단이 한 번도 실행되지 않았다. 같은 주제·하위·연관이 판단에 도달하도록 0.25로 낮췄다.
    // 표본이 8쌍뿐이라 평가 데이터로 다시 맞춰야 한다.
    static final double JUDGE_THRESHOLD = 0.25;
    static final int NEIGHBOR_LIMIT = 3;

    private final TextEmbeddingPort embeddings;
    private final TopicVectorStorePort vectors;
    private final TopicJudgePort judge;
    private final MemoryStorePort store;

    /** 판단 결과. embedding은 새 주제를 만들 때 저장할 벡터다(실패하면 null). */
    public record Decision(TopicJudgment judgment, UUID topicId, float[] embedding) {}

    /**
     * 정규화된 제목을 키로 판단 결과를 돌려준다. 같은 제목의 활성 주제가 이미 있는 후보는 빠진다.
     */
    public Map<String, Decision> decide(UUID userId, List<TopicCandidate> candidates) {
        Map<String, Decision> decisions = new HashMap<>();
        for (TopicCandidate candidate : candidates) {
            String key = MemoryAnalysisService.normalize(candidate.title());
            if (key.isEmpty() || decisions.containsKey(key) || store.findActiveTopicByTitle(userId, key).isPresent()) {
                continue;
            }
            decisions.put(key, decideOne(userId, candidate));
        }
        return decisions;
    }

    /** 새 주제의 임베딩을 저장한다. 실패해도 분석은 계속한다(검색 품질만 떨어진다). */
    public void recordEmbedding(UUID topicId, float[] embedding) {
        try {
            vectors.saveEmbedding(topicId, embedding);
        } catch (RuntimeException e) {
            log.warn("Topic embedding save failed, topic stays unembedded: topicId={}, reason={}", topicId, e.getMessage());
        }
    }

    private Decision decideOne(UUID userId, TopicCandidate candidate) {
        float[] vector = embed(candidate);
        if (vector == null) {
            return new Decision(TopicJudgment.DISTINCT, null, null);
        }
        List<NearTopic> neighbors;
        try {
            neighbors = vectors.nearestActiveTopics(userId, vector, NEIGHBOR_LIMIT);
        } catch (RuntimeException e) {
            log.warn("Topic vector search failed: {}", e.getMessage());
            return new Decision(TopicJudgment.DISTINCT, null, vector);
        }
        TopicText candidateText = new TopicText(candidate.title(), candidate.summary());
        for (NearTopic neighbor : neighbors) {
            if (neighbor.similarity() < JUDGE_THRESHOLD) {
                break; // 가까운 순서이므로 이후는 모두 임계값 아래다
            }
            UserTopic existing = store.findTopic(neighbor.topicId()).orElse(null);
            if (existing == null) {
                continue;
            }
            TopicJudgment judgment = judgeSafely(candidateText, new TopicText(existing.title(), existing.summary()));
            if (judgment != TopicJudgment.DISTINCT) {
                return new Decision(judgment, neighbor.topicId(), vector);
            }
        }
        return new Decision(TopicJudgment.DISTINCT, null, vector);
    }

    private float[] embed(TopicCandidate candidate) {
        String text = candidate.summary() == null || candidate.summary().isBlank()
                ? candidate.title() : candidate.title() + ". " + candidate.summary();
        try {
            return embeddings.embed(text);
        } catch (RuntimeException e) {
            log.warn("Topic embedding failed, treating candidate as new: {}", e.getMessage());
            return null;
        }
    }

    private TopicJudgment judgeSafely(TopicText candidate, TopicText existing) {
        try {
            return judge.judge(candidate, existing);
        } catch (RuntimeException e) {
            log.warn("Topic judgment failed, treating as DISTINCT: {}", e.getMessage());
            return TopicJudgment.DISTINCT;
        }
    }
}
