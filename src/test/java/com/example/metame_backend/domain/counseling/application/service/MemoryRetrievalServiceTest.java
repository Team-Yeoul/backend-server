package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemoryRetrievalServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final LocalDateTime NOW = LocalDateTime.now();

    @Mock
    MemoryStorePort store;

    MemoryRetrievalService service;

    @BeforeEach
    void setUp() {
        service = new MemoryRetrievalService(store);
    }

    @Test
    void blankQueryOrNonPositiveLimitReturnsNothing() {
        assertThat(service.retrieve(USER, " ", 3)).isEmpty();
        assertThat(service.retrieve(USER, "회사 일", 0)).isEmpty();
    }

    @Test
    void retractedAndSupersededInsightsAreNeverReturned() {
        when(store.findInsightsByUser(USER)).thenReturn(List.of(
                insight("회사 일이 힘들다", InsightType.UNCERTAINTY, InsightStatus.RETRACTED),
                insight("회사 일이 힘들다고 느낀다", InsightType.UNCERTAINTY, InsightStatus.SUPERSEDED)
        ));

        assertThat(service.retrieve(USER, "회사 일", 5)).isEmpty();
    }

    @Test
    void contestedInsightsStayAvailable() {
        when(store.findInsightsByUser(USER)).thenReturn(List.of(
                insight("회사 일이 힘들다", InsightType.UNCERTAINTY, InsightStatus.CONTESTED)
        ));

        List<RetrievedMemory> result = service.retrieve(USER, "회사 일", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).content()).isEqualTo("회사 일이 힘들다");
    }

    @Test
    void exactRecallDropsCandidatesWithNoOverlapWithQuery() {
        when(store.findInsightsByUser(USER)).thenReturn(List.of(
                insight("운동을 꾸준히 하고 싶다", InsightType.VALUE, InsightStatus.ACTIVE)
        ));

        // 질문과 단서가 전혀 겹치지 않으면 기억 회상 질문에서는 후보가 되지 않는다
        assertThat(service.retrieve(USER, "지난번에 말한 것 기억나?", 5)).isEmpty();
    }

    @Test
    void mmrPrefersDistinctMemoryOverNearDuplicateWithSimilarScore() {
        UserInsight first = insight("회사 상사 평가가 걱정된다", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        UserInsight duplicate = insight("회사 상사 평가가 계속 걱정된다", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        UserInsight distinct = insight("주말에는 혼자 쉬는 시간이 필요하다", InsightType.VALUE, InsightStatus.ACTIVE);
        when(store.findInsightsByUser(USER)).thenReturn(List.of(first, duplicate, distinct));

        List<RetrievedMemory> result = service.retrieve(USER, "회사 상사 평가 걱정", 2);

        assertThat(result).hasSize(2);
        // 두 번째 선택은 거의 같은 문장보다 다른 주제를 우선한다
        assertThat(result.stream().map(RetrievedMemory::content)).contains("주말에는 혼자 쉬는 시간이 필요하다");
    }

    @Test
    void affinityRewardsTypeMatchingQueryIntent() {
        assertThat(MemoryRetrievalService.affinity(QueryType.SELF_UNDERSTANDING, InsightType.VALUE)).isEqualTo(1.0);
        assertThat(MemoryRetrievalService.affinity(QueryType.EXACT_RECALL, InsightType.FACT)).isEqualTo(1.0);
        assertThat(MemoryRetrievalService.affinity(QueryType.EXACT_RECALL, InsightType.VALUE)).isLessThan(1.0);
    }

    @Test
    void bigramOverlapIgnoresSpacingAndCase() {
        assertThat(MemoryRetrievalService.bigramOverlap("Work Stress", "workstress")).isEqualTo(1.0);
        assertThat(MemoryRetrievalService.bigramOverlap("", "abc")).isEqualTo(0.0);
    }

    private UserInsight insight(String content, InsightType type, InsightStatus status) {
        return new UserInsight(UUID.randomUUID(), USER, type, content, 0.8, 0.5, status, "analysis-v1",
                NOW.minusDays(1), NOW.minusDays(1), NOW.minusDays(1), NOW.minusDays(1));
    }
}
