package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.infrastructure.ai_client.RuleQueryTypeClassifier;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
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
        service = new MemoryRetrievalService(store, new RuleQueryTypeClassifier());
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

    @Test
    void activationDecaysPerHopAndStopsAtTwoHops() {
        UserTopic a = topic("회사");
        UserTopic b = topic("팀");
        UserTopic c = topic("평가");
        UserTopic d = topic("야근");
        List<TopicRelation> relations = List.of(relation(a, b), relation(b, c), relation(c, d));

        Map<UUID, Double> activation = MemoryRetrievalService.activate(List.of(a, b, c, d), relations, "회사 일");

        // 질문과 제목이 겹치는 "회사"가 시작점(0.5)이고, 관계를 한 번 건널 때마다 0.5를 곱한다
        assertThat(activation.get(a.topicId())).isCloseTo(0.5, within(1e-9));
        assertThat(activation.get(b.topicId())).isCloseTo(0.25, within(1e-9));
        assertThat(activation.get(c.topicId())).isCloseTo(0.125, within(1e-9));
        assertThat(activation).doesNotContainKey(d.topicId());
    }

    @Test
    void activationTerminatesOnCyclesAndDoesNotReVisitTopics() {
        UserTopic a = topic("회사");
        UserTopic b = topic("팀");
        List<TopicRelation> relations = List.of(relation(a, b), relation(b, a), relation(a, b));

        Map<UUID, Double> activation = MemoryRetrievalService.activate(List.of(a, b), relations, "회사 일");

        assertThat(activation).containsOnlyKeys(a.topicId(), b.topicId());
        assertThat(activation.get(a.topicId())).isCloseTo(0.5, within(1e-9));
    }

    @Test
    void beamKeepsOnlyTheTopSeedsOfTheWidth() {
        List<UserTopic> topics = new ArrayList<>();
        for (String suffix : List.of("가", "나", "다", "라", "마", "바", "사")) {
            topics.add(topic("회사" + suffix));
        }

        Map<UUID, Double> activation = MemoryRetrievalService.activate(topics, List.of(), "회사 일");

        assertThat(activation).hasSize(MemoryRetrievalService.BEAM_WIDTH);
    }

    @Test
    void insightWhoseEvidenceMessageSitsInAMatchingTopicRanksHigher() {
        UserTopic work = topic("회사");
        UUID linkedMessage = UUID.randomUUID();
        UserInsight linked = insight("가나다", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        UserInsight unlinked = insight("라마바", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        when(store.findInsightsByUser(USER)).thenReturn(List.of(unlinked, linked));
        when(store.findActiveTopics(USER)).thenReturn(List.of(work));
        when(store.findEvidence(linked.insightId())).thenReturn(List.of(new InsightEvidence(UUID.randomUUID(),
                linked.insightId(), linkedMessage, null, EvidencePolarity.SUPPORT, 1.0, 0.8, UUID.randomUUID(), 0.8,
                NOW, null)));
        when(store.findTopicIdsByMessage(linkedMessage)).thenReturn(List.of(work.topicId()));
        when(store.findEvidence(unlinked.insightId())).thenReturn(List.of());

        List<RetrievedMemory> result = service.retrieve(USER, "회사 일", 2);

        assertThat(result.get(0).content()).isEqualTo("가나다");
        assertThat(result.get(0).score()).isGreaterThan(result.get(1).score());
    }

    @Test
    void memoryFromTheCurrentSideThreadIsPreferredAmongOtherwiseEqualMemories() {
        UUID thread = UUID.randomUUID();
        UserInsight elsewhere = insight("가나다", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        UserInsight here = insight("라마바", InsightType.UNCERTAINTY, InsightStatus.ACTIVE);
        when(store.findInsightsByUser(USER)).thenReturn(List.of(elsewhere, here));
        when(store.findSideThreadIdsOfInsight(here.insightId())).thenReturn(Set.of(thread));
        when(store.findSideThreadIdsOfInsight(elsewhere.insightId())).thenReturn(Set.of());

        List<RetrievedMemory> result = service.search(USER, "회사 일", thread, 1).memories();

        assertThat(result).singleElement().satisfies(m -> assertThat(m.content()).isEqualTo("라마바"));
    }

    private UserTopic topic(String title) {
        return new UserTopic(UUID.randomUUID(), USER, title, null, TopicStatus.ACTIVE, null, "analysis-v1",
                NOW, NOW, NOW, NOW);
    }

    private TopicRelation relation(UserTopic from, UserTopic to) {
        return new TopicRelation(UUID.randomUUID(), from.topicId(), to.topicId(), RelationType.RELATED, 0.8,
                "관련", "analysis-v1", NOW);
    }

    private UserInsight insight(String content, InsightType type, InsightStatus status) {
        return new UserInsight(UUID.randomUUID(), USER, type, content, 0.8, 0.5, status, "analysis-v1",
                NOW.minusDays(1), NOW.minusDays(1), NOW.minusDays(1), NOW.minusDays(1));
    }
}
