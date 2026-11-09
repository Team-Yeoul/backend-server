package com.example.metame_backend.domain.counseling.domain.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 주제 병합 계획 (명세 §38). B를 A로 합칠 때 바뀌어야 할 관계와 주제 상태를 계산한다. 저장은 하지 않는다.
 *
 * 절차는 명세 순서를 따른다: canonical 탐색 → 같으면 종료 → 들어오는·나가는 관계 재연결 → 자기 관계 제거 →
 * 중복 관계 병합 → SUBTOPIC 순환 검사 → B를 MERGED로 표시 → 병합 체인 압축.
 */
public final class TopicMergePlanner {

    private TopicMergePlanner() {}

    /**
     * @param mergedInto 사용자 주제 id → merged_into_topic_id (없으면 null)
     * @param relations  사용자의 모든 관계
     */
    public static Plan plan(UUID sourceId, UUID targetId, Map<UUID, UUID> mergedInto, List<TopicRelation> relations) {
        UUID b = resolve(sourceId, mergedInto);
        UUID a = resolve(targetId, mergedInto);
        if (a.equals(b)) {
            return Plan.NOOP;
        }

        // 관계 키(from, to, type)는 B와 상관없는 관계로 먼저 채운다
        Set<String> keys = new HashSet<>();
        List<TopicRelation> touching = new ArrayList<>();
        List<TopicRelationRules.Edge> subtopicEdges = new ArrayList<>();
        for (TopicRelation r : relations) {
            if (r.fromTopicId().equals(b) || r.toTopicId().equals(b)) {
                touching.add(r);
                continue;
            }
            TopicRelationRules.Edge existingEdge = TopicRelationRules.canonical(r.fromTopicId(), r.toTopicId(), r.relationType());
            keys.add(key(existingEdge.from(), existingEdge.to(), existingEdge.type()));
            if (r.relationType() == RelationType.SUBTOPIC) {
                subtopicEdges.add(new TopicRelationRules.Edge(r.fromTopicId(), r.toTopicId(), RelationType.SUBTOPIC));
            }
        }

        List<UUID> toDelete = new ArrayList<>();
        List<TopicRelation> toAdd = new ArrayList<>();
        for (TopicRelation r : touching) {
            toDelete.add(r.relationId());
            UUID from = r.fromTopicId().equals(b) ? a : r.fromTopicId();
            UUID to = r.toTopicId().equals(b) ? a : r.toTopicId();
            if (from.equals(to)) {
                continue; // 자기 관계 제거
            }
            TopicRelationRules.Edge edge = TopicRelationRules.canonical(from, to, r.relationType());
            if (keys.contains(key(edge.from(), edge.to(), edge.type()))) {
                continue; // 같은 관계가 이미 있으면 하나로 합친다
            }
            if (edge.type() == RelationType.SUBTOPIC
                    && TopicRelationRules.wouldCreateSubtopicCycle(subtopicEdges, edge.from(), edge.to())) {
                continue; // 순환이 생기는 SUBTOPIC은 버린다
            }
            keys.add(key(edge.from(), edge.to(), edge.type()));
            if (edge.type() == RelationType.SUBTOPIC) {
                subtopicEdges.add(edge);
            }
            toAdd.add(new TopicRelation(UUID.randomUUID(), edge.from(), edge.to(), edge.type(), r.confidence(),
                    r.relationSummary(), r.analysisVersion(), r.createdAt()));
        }

        // B를 가리키던 주제는 A를 가리키게 한다 (병합 체인 압축: 항상 최종 주제를 가리키도록 유지한다)
        List<UUID> repoint = new ArrayList<>();
        for (Map.Entry<UUID, UUID> entry : mergedInto.entrySet()) {
            if (b.equals(entry.getValue())) {
                repoint.add(entry.getKey());
            }
        }
        return new Plan(a, b, toDelete, toAdd, repoint);
    }

    // B가 이미 다른 주제로 합쳐졌다면 그 끝까지 따라간다
    static UUID resolve(UUID topicId, Map<UUID, UUID> mergedInto) {
        UUID current = topicId;
        Set<UUID> seen = new HashSet<>();
        while (mergedInto.get(current) != null && seen.add(current)) {
            current = mergedInto.get(current);
        }
        return current;
    }

    private static String key(UUID from, UUID to, RelationType type) {
        return from + "|" + to + "|" + type;
    }

    /** 계획 결과. repointTopicIds는 B를 가리키던 주제들이다. */
    public record Plan(UUID survivorId, UUID mergedId, List<UUID> relationsToDelete,
                       List<TopicRelation> relationsToAdd, List<UUID> repointTopicIds) {

        static final Plan NOOP = new Plan(null, null, List.of(), List.of(), List.of());

        public boolean isNoop() {
            return survivorId == null;
        }
    }
}
