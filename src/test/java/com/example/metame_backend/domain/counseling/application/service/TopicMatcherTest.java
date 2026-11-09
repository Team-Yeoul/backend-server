package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.TopicCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicJudgePort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicVectorStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicVectorStorePort.NearTopic;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TopicMatcherTest {

    @Mock TextEmbeddingPort embeddings;
    @Mock TopicVectorStorePort vectors;
    @Mock TopicJudgePort judge;
    @Mock MemoryStorePort store;

    TopicMatcher matcher;

    final UUID userId = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.of(2026, 11, 9, 10, 0);
    final float[] vector = {0.1f, 0.2f, 0.3f};

    @BeforeEach
    void setup() {
        matcher = new TopicMatcher(embeddings, vectors, judge, store);
        lenient().when(embeddings.embed(anyString())).thenReturn(vector);
        lenient().when(store.findActiveTopicByTitle(any(), anyString())).thenReturn(Optional.empty());
    }

    private UserTopic topic(UUID id, String title) {
        return new UserTopic(id, userId, title, "요약", TopicStatus.ACTIVE, null, "analysis-v1", now, now, now, now);
    }

    private List<TopicCandidate> candidate(String title) {
        return List.of(new TopicCandidate(title, "요약", List.of(0)));
    }

    @Test
    void neighborAboveThresholdIsJudgedAndItsVerdictKept() {
        UUID existing = UUID.randomUUID();
        given(vectors.nearestActiveTopics(userId, vector, TopicMatcher.NEIGHBOR_LIMIT))
                .willReturn(List.of(new NearTopic(existing, 0.92)));
        given(store.findTopic(existing)).willReturn(Optional.of(topic(existing, "운동")));
        given(judge.judge(any(), any())).willReturn(TopicJudgment.SAME);

        var decisions = matcher.decide(userId, candidate("운동 습관"));

        assertThat(decisions.get("운동 습관").judgment()).isEqualTo(TopicJudgment.SAME);
        assertThat(decisions.get("운동 습관").topicId()).isEqualTo(existing);
        assertThat(decisions.get("운동 습관").embedding()).isEqualTo(vector);
    }

    @Test
    void neighborsBelowThresholdAreNeverJudged() {
        given(vectors.nearestActiveTopics(any(), any(), anyInt()))
                .willReturn(List.of(new NearTopic(UUID.randomUUID(), TopicMatcher.JUDGE_THRESHOLD - 0.01)));

        var decisions = matcher.decide(userId, candidate("날씨"));

        assertThat(decisions.get("날씨").judgment()).isEqualTo(TopicJudgment.DISTINCT);
        verify(judge, never()).judge(any(), any());
    }

    @Test
    void neighborsAreJudgedInOrderUntilOneIsNotDistinct() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        given(vectors.nearestActiveTopics(any(), any(), anyInt())).willReturn(List.of(
                new NearTopic(first, 0.95), new NearTopic(second, 0.85)));
        given(store.findTopic(first)).willReturn(Optional.of(topic(first, "운동")));
        given(store.findTopic(second)).willReturn(Optional.of(topic(second, "건강")));
        given(judge.judge(any(), any())).willReturn(TopicJudgment.DISTINCT, TopicJudgment.RELATED);

        var decisions = matcher.decide(userId, candidate("요가"));

        assertThat(decisions.get("요가").judgment()).isEqualTo(TopicJudgment.RELATED);
        assertThat(decisions.get("요가").topicId()).isEqualTo(second);
    }

    @Test
    void embeddingFailureMakesTheCandidateNewWithoutSearching() {
        given(embeddings.embed(anyString())).willThrow(new RuntimeException("titan down"));

        var decisions = matcher.decide(userId, candidate("새 주제"));

        assertThat(decisions.get("새 주제").judgment()).isEqualTo(TopicJudgment.DISTINCT);
        assertThat(decisions.get("새 주제").embedding()).isNull();
        verify(vectors, never()).nearestActiveTopics(any(), any(), anyInt());
    }

    @Test
    void judgeFailureIsTreatedAsDistinctAndKeepsTheEmbedding() {
        UUID existing = UUID.randomUUID();
        given(vectors.nearestActiveTopics(any(), any(), anyInt())).willReturn(List.of(new NearTopic(existing, 0.9)));
        given(store.findTopic(existing)).willReturn(Optional.of(topic(existing, "운동")));
        given(judge.judge(any(), any())).willThrow(new RuntimeException("model down"));

        var decisions = matcher.decide(userId, candidate("요가"));

        assertThat(decisions.get("요가").judgment()).isEqualTo(TopicJudgment.DISTINCT);
        assertThat(decisions.get("요가").embedding()).isEqualTo(vector);
    }

    @Test
    void measuredSameTopicAndChildPairsReachTheJudgeAtTheCurrentThreshold() {
        // 라이브 측정에서 같은 주제(0.42~0.55)와 하위(0.26) 쌍이 판단에 도달해야 한다
        assertThat(0.264).isGreaterThanOrEqualTo(TopicMatcher.JUDGE_THRESHOLD);
        assertThat(0.421).isGreaterThanOrEqualTo(TopicMatcher.JUDGE_THRESHOLD);
        assertThat(0.099).isLessThan(TopicMatcher.JUDGE_THRESHOLD);
    }

    @Test
    void candidateWithAnExactActiveTitleIsSkipped() {
        given(store.findActiveTopicByTitle(userId, "운동")).willReturn(Optional.of(topic(UUID.randomUUID(), "운동")));

        assertThat(matcher.decide(userId, candidate("운동"))).isEmpty();
        verify(embeddings, never()).embed(anyString());
    }

    @Test
    void failedEmbeddingSaveDoesNotStopTheAnalysis() {
        org.mockito.BDDMockito.willThrow(new RuntimeException("db down")).given(vectors)
                .saveEmbedding(any(), any());

        matcher.recordEmbedding(UUID.randomUUID(), vector);
    }
}
