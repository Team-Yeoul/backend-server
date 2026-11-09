package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;

import java.util.List;
import java.util.UUID;

/**
 * 배치 대화에서 주제·인사이트·관계 후보를 뽑는 포트 (LLM 구현 예정).
 * 인덱스는 입력 메시지 목록의 위치다. 인사이트 근거 인덱스는 USER 메시지여야 한다 (§30).
 */
public interface MemoryAnalyzerPort {

    AnalysisResult analyze(List<AnalyzedMessage> messages);

    record AnalyzedMessage(int index, UUID messageId, boolean fromUser, String content) {}

    record AnalysisResult(
            List<TopicCandidate> topics,
            List<InsightCandidate> insights,
            List<RelationCandidate> relations,
            String batchSummary) {

        public AnalysisResult(List<TopicCandidate> topics, List<InsightCandidate> insights,
                              List<RelationCandidate> relations) {
            this(topics, insights, relations, "");
        }

        public static AnalysisResult empty() {
            return new AnalysisResult(List.of(), List.of(), List.of());
        }
    }

    record TopicCandidate(String title, String summary, List<Integer> messageIndexes) {}

    record InsightCandidate(
            InsightType type,
            String content,
            EvidencePolarity polarity,
            double explicitness,
            int messageIndex) {}

    record RelationCandidate(String fromTitle, String toTitle, RelationType type, double confidence, String summary) {}
}
