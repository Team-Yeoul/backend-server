package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 검색 가중치 조정 (명세 §89 초기 버전).
 *
 * 정답(관련 기억 번호)은 제가 쓴 라벨이다. 표본이 작아(개발 12개, 검증 8개) 결과의 신뢰도는 낮다.
 * 가중치는 개발셋에서만 고르고, 검증셋 점수를 따로 보고한다. 검증셋 점수가 함께 오르지 않으면 조정 결과를 채택하지 않는다.
 *
 * 튜닝 실행: TUNE_RETRIEVAL=true ./gradlew test --tests '*RetrievalWeightTuningTest'
 */
class RetrievalWeightTuningTest {

    record M(String content, InsightType type, double confidence, int daysAgo, int evidence, String topic) {}

    record Q(String name, String query, List<M> memories, List<String[]> topicRelations, Set<Integer> relevant) {}

    static final List<Q> DEV = List.of(
            new Q("회사 상사", "회사에서 상사 얘기만 나오면 긴장돼요", List.of(
                    new M("상사 평가를 걱정하는 편이다", InsightType.UNCERTAINTY, 0.7, 3, 2, "회사"),
                    new M("주말에는 혼자 쉬고 싶어 한다", InsightType.VALUE, 0.8, 10, 3, "휴식"),
                    new M("아침 운동을 꾸준히 하고 싶다", InsightType.VALUE, 0.6, 20, 1, "운동"),
                    new M("회사 동료와 점심을 자주 먹는다", InsightType.FACT, 0.9, 5, 4, "회사"),
                    new M("비 오는 날 기분이 가라앉는다", InsightType.PATTERN, 0.5, 30, 1, null)), List.of(), Set.of(0)),
            new Q("수면", "요즘 자꾸 잠이 안 와요", List.of(
                    new M("요즘 수면이 불규칙하다", InsightType.CHANGE, 0.6, 2, 2, "수면"),
                    new M("수면 시간을 늘리고 싶다", InsightType.VALUE, 0.7, 40, 2, "수면"),
                    new M("가족과 자주 통화한다", InsightType.FACT, 0.9, 5, 3, "가족"),
                    new M("커피를 하루 세 잔 마신다", InsightType.FACT, 0.8, 15, 2, null)), List.of(), Set.of(0, 1)),
            new Q("여행 기억", "지난번에 말했던 여행 계획 기억나?", List.of(
                    new M("여행은 제주도로 가고 싶다", InsightType.FACT, 0.9, 25, 1, "여행"),
                    new M("회사 프로젝트 마감이 다가온다", InsightType.UNCERTAINTY, 0.5, 3, 2, "회사"),
                    new M("혼자 있는 시간을 좋아한다", InsightType.VALUE, 0.8, 60, 4, null),
                    new M("매일 일기를 쓴다", InsightType.FACT, 0.7, 50, 3, null)), List.of(), Set.of(0)),
            new Q("나는 어떤 사람", "나는 어떤 사람인 것 같아?", List.of(
                    new M("혼자 생각을 정리하는 편이다", InsightType.PATTERN, 0.8, 10, 4, null),
                    new M("가치는 솔직함에 있다", InsightType.VALUE, 0.9, 20, 5, null),
                    new M("주말 약속을 자주 취소한다", InsightType.FACT, 0.6, 4, 1, "약속"),
                    new M("커피 취향이 바뀌었다", InsightType.CHANGE, 0.5, 35, 1, null)), List.of(), Set.of(0, 1)),
            new Q("미루기", "왜 자꾸 일을 미루게 될까", List.of(
                    new M("해야 할 일을 미루는 습관이 있다", InsightType.PATTERN, 0.8, 6, 3, "미루기"),
                    new M("운동 계획을 자주 미룬다", InsightType.PATTERN, 0.7, 12, 2, "운동"),
                    new M("점심 메뉴를 고르는 것을 좋아한다", InsightType.PREFERENCE, 0.6, 8, 1, null)),
                    List.<String[]>of(new String[] {"미루기", "운동"}), Set.of(0, 1)),
            new Q("회사 일 버거움", "요즘 회사 일이 버거워요", List.of(
                    new M("회사 업무량이 많아 지쳐 있다", InsightType.UNCERTAINTY, 0.7, 2, 2, "회사"),
                    new M("상사 평가를 걱정하는 편이다", InsightType.UNCERTAINTY, 0.7, 20, 2, "회사"),
                    new M("주말에는 혼자 쉬고 싶어 한다", InsightType.VALUE, 0.8, 10, 3, "휴식"),
                    new M("친구와 여행 가기를 좋아한다", InsightType.PREFERENCE, 0.5, 50, 1, "여행")), List.of(), Set.of(0, 1)),
            new Q("반려동물", "예전에 말한 반려동물 얘기 기억해?", List.of(
                    new M("강아지를 키우고 싶다고 했다", InsightType.FACT, 0.9, 30, 1, "반려동물"),
                    new M("독서 모임에 나가고 싶다", InsightType.VALUE, 0.6, 10, 1, "독서"),
                    new M("퇴근 후 산책을 한다", InsightType.FACT, 0.8, 3, 2, "운동")), List.of(), Set.of(0)),
            new Q("친구 서운함", "친구 관계에서 서운함을 자주 느껴요", List.of(
                    new M("친구의 연락을 기다리는 편이다", InsightType.PATTERN, 0.7, 9, 2, "친구"),
                    new M("서운함을 말로 표현하지 않는다", InsightType.PATTERN, 0.8, 15, 3, null),
                    new M("회사 업무를 빨리 끝내는 편이다", InsightType.FACT, 0.7, 10, 2, "회사"),
                    new M("새로운 취미를 찾고 싶다", InsightType.VALUE, 0.5, 25, 1, null)), List.of(), Set.of(0, 1)),
            new Q("감정 대처", "감정이 격해질 때 어떻게 대처하는 편이야?", List.of(
                    new M("화가 나면 혼자 방에 들어가 있는다", InsightType.PATTERN, 0.8, 7, 3, null),
                    new M("운동으로 스트레스를 푼다", InsightType.PATTERN, 0.6, 30, 2, "운동"),
                    new M("커피 취향이 바뀌었다", InsightType.CHANGE, 0.5, 35, 1, null)), List.of(), Set.of(0, 1)),
            new Q("돈 걱정", "돈 관리가 요즘 걱정이에요", List.of(
                    new M("월급의 대부분을 저축한다", InsightType.FACT, 0.9, 20, 2, "돈"),
                    new M("충동 구매를 자주 후회한다", InsightType.PATTERN, 0.6, 5, 2, "돈"),
                    new M("주말에는 혼자 쉬고 싶어 한다", InsightType.VALUE, 0.8, 10, 3, "휴식")),
                    List.<String[]>of(new String[] {"돈", "휴식"}), Set.of(0, 1)),
            new Q("가족", "가족과 대화가 어색해졌어", List.of(
                    new M("부모님과 주말마다 통화한다", InsightType.FACT, 0.9, 15, 3, "가족"),
                    new M("가족 모임이 부담스럽다", InsightType.UNCERTAINTY, 0.6, 8, 2, "가족"),
                    new M("여행 계획을 세우는 것을 좋아한다", InsightType.PREFERENCE, 0.7, 40, 2, "여행")), List.of(), Set.of(0, 1)),
            new Q("현재 마음", "지금 제 마음 상태를 정리해 주실래요", List.of(
                    new M("요즘 무기력함을 자주 느낀다", InsightType.UNCERTAINTY, 0.7, 1, 2, null),
                    new M("예전보다 의욕이 줄었다", InsightType.CHANGE, 0.7, 3, 2, null),
                    new M("독서를 즐긴다", InsightType.FACT, 0.9, 60, 5, "독서"),
                    new M("사진 찍기가 취미다", InsightType.FACT, 0.9, 90, 4, null)), List.of(), Set.of(0, 1)));

    static final List<Q> HOLDOUT = List.of(
            new Q("발표 떨림", "회사에서 발표할 때 떨려요", List.of(
                    new M("발표 전에 지나치게 준비하는 편이다", InsightType.PATTERN, 0.8, 5, 3, "발표"),
                    new M("회사 회의에서 의견을 잘 말하지 않는다", InsightType.PATTERN, 0.7, 12, 2, "회사"),
                    new M("주말 등산을 좋아한다", InsightType.FACT, 0.8, 30, 2, "운동"),
                    new M("커피를 자주 마신다", InsightType.FACT, 0.6, 40, 1, null)), List.of(), Set.of(0, 1)),
            new Q("체중", "요즘 체중 관리가 잘 안 돼요", List.of(
                    new M("식단 조절을 시작하고 싶다", InsightType.VALUE, 0.7, 4, 2, "식단"),
                    new M("운동 가기 전 준비가 오래 걸린다", InsightType.PATTERN, 0.6, 14, 2, "운동"),
                    new M("음악 듣는 것을 좋아한다", InsightType.FACT, 0.8, 50, 2, null)), List.of(), Set.of(0, 1)),
            new Q("이사", "지난주에 이야기했던 이사 계획 기억나?", List.of(
                    new M("이사를 고려하고 있다", InsightType.FACT, 0.8, 7, 2, "이사"),
                    new M("직장 근처로 옮기고 싶다", InsightType.VALUE, 0.6, 7, 1, "이사"),
                    new M("친구와 술자리를 즐긴다", InsightType.FACT, 0.7, 40, 3, null)), List.of(), Set.of(0, 1)),
            new Q("가치", "나는 어떤 가치를 중요하게 생각해?", List.of(
                    new M("정직함을 가장 중요하게 여긴다", InsightType.VALUE, 0.9, 20, 4, null),
                    new M("회사 일이 바빠 쉬는 날이 적다", InsightType.FACT, 0.6, 5, 2, "회사"),
                    new M("가끔 가족에게 서운하다", InsightType.UNCERTAINTY, 0.5, 9, 1, "가족"),
                    new M("마감 전 몰아서 일한다", InsightType.PATTERN, 0.7, 15, 3, "미루기")), List.of(), Set.of(0)),
            new Q("피곤함", "왜 나는 항상 피곤할까", List.of(
                    new M("수면 시간이 일정하지 않다", InsightType.FACT, 0.8, 6, 2, "수면"),
                    new M("스트레스를 받으면 식욕이 줄어든다", InsightType.PATTERN, 0.7, 20, 2, null),
                    new M("여행 사진을 정리하는 것이 즐겁다", InsightType.FACT, 0.7, 60, 2, "여행"),
                    new M("점심을 가볍게 먹는다", InsightType.FACT, 0.6, 4, 1, null)), List.of(), Set.of(0, 1)),
            new Q("연락", "친구들이랑 연락이 뜸해졌어", List.of(
                    new M("친구에게 먼저 연락하기 어려워한다", InsightType.PATTERN, 0.8, 12, 3, "친구"),
                    new M("친구 생일을 잘 챙긴다", InsightType.FACT, 0.7, 30, 2, "친구"),
                    new M("회사 동료와 금방 친해진다", InsightType.FACT, 0.6, 25, 2, "회사")),
                    List.<String[]>of(new String[] {"친구", "회사"}), Set.of(0)),
            new Q("기분", "요즘 기분이 왜 자꾸 가라앉지", List.of(
                    new M("비 오는 날 기분이 가라앉는다", InsightType.PATTERN, 0.6, 30, 1, null),
                    new M("최근 무기력함이 늘었다", InsightType.CHANGE, 0.7, 2, 2, null),
                    new M("커피 취향이 바뀌었다", InsightType.CHANGE, 0.5, 35, 1, null),
                    new M("운동을 하면 기분이 나아진다", InsightType.PATTERN, 0.8, 9, 3, "운동")), List.of(), Set.of(0, 1, 3)),
            new Q("갈등", "나는 사람들과 갈등이 생기면 어떻게 해?", List.of(
                    new M("갈등을 피하려고 말을 아낀다", InsightType.PATTERN, 0.8, 7, 3, null),
                    new M("논쟁보다 대화로 풀려고 한다", InsightType.VALUE, 0.7, 18, 2, null),
                    new M("여행 계획을 세우는 것이 취미다", InsightType.FACT, 0.7, 50, 2, "여행"),
                    new M("회사 프로젝트가 늦어지고 있다", InsightType.FACT, 0.6, 3, 1, "회사")), List.of(), Set.of(0, 1)));

    @Test
    @EnabledIfEnvironmentVariable(named = "TUNE_RETRIEVAL", matches = "true")
    void tuneWeightsOnDevAndReportHoldout() {
        double[] start = toArray(MemoryRetrievalService.DEFAULT_WEIGHTS);
        double[] normalizedStart = normalize(start);
        System.out.printf("default  dev=%.3f holdout=%.3f%n", score(normalizedStart, DEV), score(normalizedStart, HOLDOUT));

        double[] best = normalizedStart;
        double bestDev = score(best, DEV);
        for (int round = 0; round < 3; round++) {
            for (int dim = 0; dim < 6; dim++) {
                for (double v = 0; v <= 0.6 + 1e-9; v += 0.05) {
                    double[] candidate = best.clone();
                    candidate[dim] = v;
                    if (sum(candidate) == 0) {
                        continue;
                    }
                    candidate = normalize(candidate);
                    double dev = score(candidate, DEV);
                    if (dev > bestDev + 1e-9) {
                        bestDev = dev;
                        best = candidate;
                    }
                }
            }
        }
        System.out.printf("tuned    dev=%.3f holdout=%.3f%n", bestDev, score(best, HOLDOUT));
        System.out.printf("tuned weights sim=%.2f graph=%.2f conf=%.2f curr=%.2f aff=%.2f ev=%.2f%n",
                best[0], best[1], best[2], best[3], best[4], best[5]);
        System.out.printf("default normalized sim=%.2f graph=%.2f conf=%.2f curr=%.2f aff=%.2f ev=%.2f%n",
                normalizedStart[0], normalizedStart[1], normalizedStart[2], normalizedStart[3], normalizedStart[4], normalizedStart[5]);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "TUNE_RETRIEVAL", matches = "true")
    void sensitivityOfTheMetricToSingleWeights() {
        double[][] probes = {
                {1, 0, 0, 0, 0, 0}, {0, 1, 0, 0, 0, 0}, {0, 0, 1, 0, 0, 0},
                {0, 0, 0, 1, 0, 0}, {0, 0, 0, 0, 1, 0}, {0, 0, 0, 0, 0, 1},
                {0.35, 0.10, 0.20, 0.20, 0.10, 0.05}};
        String[] names = {"sim", "graph", "conf", "curr", "aff", "ev", "default"};
        for (int i = 0; i < probes.length; i++) {
            System.out.printf("probe %-8s dev=%.3f holdout=%.3f%n", names[i], score(probes[i], DEV), score(probes[i], HOLDOUT));
        }
    }

    @Test
    void defaultWeightsHoldoutScoreDoesNotRegress() {
        double holdout = score(normalize(toArray(MemoryRetrievalService.DEFAULT_WEIGHTS)), HOLDOUT);
        System.out.printf("default holdout nDCG@3 = %.3f%n", holdout);
        // 회귀 방지: 검증셋 점수가 이 값 아래로 떨어지면 검색 로직 변경을 확인한다. 현재 값은 2026-11-09 측정치다.
        assertThat(holdout).isGreaterThanOrEqualTo(0.70);
    }

    static double score(double[] w, List<Q> cases) {
        double total = 0;
        for (Q q : cases) {
            total += ndcg3(rank(w, q), q.relevant());
        }
        return total / cases.size();
    }

    static List<Integer> rank(double[] w, Q q) {
        MemoryStorePort store = mock(MemoryStorePort.class);
        UUID user = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        Map<String, UUID> topicIds = new HashMap<>();
        List<UserTopic> topics = new ArrayList<>();
        List<UserInsight> insights = new ArrayList<>();
        Map<String, Integer> indexByContent = new HashMap<>();
        for (int i = 0; i < q.memories().size(); i++) {
            M m = q.memories().get(i);
            indexByContent.put(m.content(), i);
            UUID insightId = UUID.randomUUID();
            LocalDateTime at = now.minusDays(m.daysAgo());
            insights.add(new UserInsight(insightId, user, m.type(), m.content(), m.confidence(), 0.5,
                    InsightStatus.ACTIVE, "analysis-v1", at, at, at, at));
            UUID message = m.topic() == null ? null : UUID.randomUUID();
            List<InsightEvidence> evidence = new ArrayList<>();
            for (int k = 0; k < m.evidence(); k++) {
                evidence.add(new InsightEvidence(UUID.randomUUID(), insightId, message, null, EvidencePolarity.SUPPORT,
                        1.0, 0.8, UUID.randomUUID(), 0.8, at, null));
            }
            when(store.findEvidence(insightId)).thenReturn(evidence);
            if (m.topic() != null) {
                UUID topicId = topicIds.computeIfAbsent(m.topic(), t -> UUID.randomUUID());
                when(store.findTopicIdsByMessage(message)).thenReturn(List.of(topicId));
            }
        }
        for (String title : topicIds.keySet()) {
            topics.add(new UserTopic(topicIds.get(title), user, title, null, TopicStatus.ACTIVE, null, "analysis-v1",
                    now, now, now, now));
        }
        List<TopicRelation> relations = new ArrayList<>();
        for (String[] pair : q.topicRelations()) {
            relations.add(new TopicRelation(UUID.randomUUID(), topicIds.get(pair[0]), topicIds.get(pair[1]),
                    RelationType.RELATED, 0.8, "관련", "analysis-v1", now));
        }
        when(store.findInsightsByUser(user)).thenReturn(insights);
        when(store.findActiveTopics(user)).thenReturn(topics);
        when(store.findRelationsByUser(user)).thenReturn(relations);

        MemoryRetrievalService.Weights weights = new MemoryRetrievalService.Weights(w[0], w[1], w[2], w[3], w[4], w[5]);
        List<RetrievedMemory> result = new MemoryRetrievalService(store, weights, new com.example.metame_backend.domain.counseling.infrastructure.ai_client.RuleQueryTypeClassifier()).retrieve(user, q.query(), 3);
        List<Integer> ranked = new ArrayList<>();
        for (RetrievedMemory r : result) {
            ranked.add(indexByContent.get(r.content()));
        }
        return ranked;
    }

    /** 상위 3개에 대한 nDCG (이진 관련도). 관련 기억이 없으면 0. */
    static double ndcg3(List<Integer> ranked, Set<Integer> relevant) {
        double dcg = 0;
        for (int i = 0; i < Math.min(3, ranked.size()); i++) {
            if (relevant.contains(ranked.get(i))) {
                dcg += 1.0 / (Math.log(i + 2) / Math.log(2));
            }
        }
        double ideal = 0;
        for (int i = 0; i < Math.min(3, relevant.size()); i++) {
            ideal += 1.0 / (Math.log(i + 2) / Math.log(2));
        }
        return ideal == 0 ? 0 : dcg / ideal;
    }

    static double[] toArray(MemoryRetrievalService.Weights w) {
        return new double[] {w.similarity(), w.graph(), w.confidence(), w.currentness(), w.affinity(), w.evidence()};
    }

    static double sum(double[] w) {
        double s = 0;
        for (double v : w) {
            s += v;
        }
        return s;
    }

    static double[] normalize(double[] w) {
        double s = sum(w);
        double[] out = new double[w.length];
        for (int i = 0; i < w.length; i++) {
            out[i] = w[i] / s;
        }
        return out;
    }
}
