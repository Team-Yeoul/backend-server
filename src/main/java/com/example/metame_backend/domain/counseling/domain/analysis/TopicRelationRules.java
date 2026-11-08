package com.example.metame_backend.domain.counseling.domain.analysis;

import java.util.List;
import java.util.UUID;

/** 주제 관계 규칙 (명세 §22, §23). 저장 전에 정규화하고 SUBTOPIC 순환을 막는다. */
public final class TopicRelationRules {

    private TopicRelationRules() {}

    /** 한 쌍의 주제 사이 관계. 대칭 관계는 UUID 순서로 한 방향만 저장한다. */
    public record Edge(UUID from, UUID to, RelationType type) {}

    public static Edge canonical(UUID from, UUID to, RelationType type) {
        if (from.equals(to)) {
            throw new IllegalArgumentException("자기 자신과의 관계는 저장할 수 없습니다.");
        }
        if (type.isSymmetric() && from.compareTo(to) > 0) {
            return new Edge(to, from, type);
        }
        return new Edge(from, to, type);
    }

    /**
     * SUBTOPIC 간선 from→to를 추가했을 때 순환이 생기는지 본다.
     * 기존 SUBTOPIC 간선에서 to가 from에 도달할 수 있으면 순환이다.
     */
    public static boolean wouldCreateSubtopicCycle(List<Edge> existingSubtopicEdges, UUID from, UUID to) {
        if (from.equals(to)) {
            return true;
        }
        java.util.Set<UUID> visited = new java.util.HashSet<>();
        java.util.Deque<UUID> stack = new java.util.ArrayDeque<>();
        stack.push(to);
        while (!stack.isEmpty()) {
            UUID current = stack.pop();
            if (current.equals(from)) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (Edge edge : existingSubtopicEdges) {
                if (edge.type() == RelationType.SUBTOPIC && edge.from().equals(current)) {
                    stack.push(edge.to());
                }
            }
        }
        return false;
    }
}
