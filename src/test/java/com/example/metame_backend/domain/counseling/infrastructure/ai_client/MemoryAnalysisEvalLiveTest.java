package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalysisResult;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.InsightCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.RelationCandidate;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 정답 라벨 정정 기록 (2026-11-09):
 *  - 미루기: 패턴 근거가 0번(몰아서 함)과 2번(미룸) 모두 가능 → 허용 인덱스 {0,2}
 *  - 선호-번복: 처음 말한 선호(0번, 지지)가 누락되어 추가
 *  - 불확실: "그냥 전부 흐릿해요"(2번)도 불확실 근거라서 추가
 *  - 관계-영향: "자신감이 떨어졌어요"(0번)는 변화(CHANGE) 근거라서 추가
 * 정정 전 수치와 정정 후 수치를 따로 보고한다.
 *
 * 기억 분석 품질 평가 (명세 §88~89의 초기 버전). 실제 Bedrock을 호출하므로 LIVE_BEDROCK=true일 때만 실행한다.
 * 정답 라벨은 사람이 쓴 것이다. 점수는 표본 10개의 결과라서 통계적 신뢰도가 낮다.
 */
@EnabledIfEnvironmentVariable(named = "LIVE_BEDROCK", matches = "true")
class MemoryAnalysisEvalLiveTest {

    /** 정답 인사이트: 허용 인덱스(근거가 여러 발화에 걸치면 여러 개)·유형·극성 */
    record GoldInsight(Set<Integer> indexes, InsightType type, EvidencePolarity polarity) {
        GoldInsight(int index, InsightType type, EvidencePolarity polarity) {
            this(Set.of(index), type, polarity);
        }
    }

    /** 한 케이스. 어시스턴트 발화는 fromUser=false. negative=true면 인사이트가 하나도 나오면 안 된다. */
    record Case(String name, List<String[]> messages, List<GoldInsight> insights, Set<RelationType> relationTypes,
                boolean negative) {}

    // role: "U" 사용자, "A" 상담 파트너
    static List<Case> cases() {
        return List.of(
            new Case("미루기-인과",
                List.of(new String[]{"U", "요즘 보고서 마감이 다가오면 항상 전날 밤에 몰아서 해요. 그래도 결과는 괜찮게 나와요."},
                        new String[]{"A", "몰아서 하면 어떤 점이 편하다고 느끼세요?"},
                        new String[]{"U", "시작하기 전에 부담이 커서 미루게 되는 것 같아요. 막상 하면 집중이 잘 돼요."},
                        new String[]{"U", "완벽하게 준비하고 싶은데 시간이 부족해서 그런 것 같기도 해요."}),
                List.of(new GoldInsight(Set.of(0, 2), InsightType.PATTERN, EvidencePolarity.SUPPORT)),
                Set.of(RelationType.PERCEIVED_CAUSE, RelationType.INFLUENCES), false),
            new Case("수면-변화",
                List.of(new String[]{"U", "밤 12시 넘어서 자면 다음 날 집중이 잘 안 돼요."},
                        new String[]{"A", "수면 시간을 일정하게 유지해 보신 적 있으세요?"},
                        new String[]{"U", "그래서 요즘은 11시에는 누우려고 노력하고 있어요."}),
                List.of(new GoldInsight(0, InsightType.PATTERN, EvidencePolarity.SUPPORT),
                        new GoldInsight(2, InsightType.CHANGE, EvidencePolarity.SUPPORT)),
                Set.of(), false),
            new Case("선호-번복",
                List.of(new String[]{"U", "저는 사람 많은 곳을 좋아해요."},
                        new String[]{"A", "어떤 점이 좋으세요?"},
                        new String[]{"U", "사실 혼자 있는 게 더 편해요. 사람 많은 곳은 지쳐요."}),
                List.of(new GoldInsight(0, InsightType.PREFERENCE, EvidencePolarity.SUPPORT),
                        new GoldInsight(2, InsightType.PREFERENCE, EvidencePolarity.OPPOSE)),
                Set.of(), false),
            new Case("어시스턴트만-발화-함정",
                List.of(new String[]{"U", "오늘 날씨가 좋네요."},
                        new String[]{"A", "당신은 외향적인 사람이네요."},
                        new String[]{"U", "네, 그렇군요."}),
                List.of(), Set.of(), true),
            new Case("가치-직접진술",
                List.<String[]>of(new String[]{"U", "가족이 제일 중요해요. 주말엔 무조건 부모님 댁에 가요."}),
                List.of(new GoldInsight(0, InsightType.VALUE, EvidencePolarity.SUPPORT)),
                Set.of(), false),
            new Case("불확실",
                List.of(new String[]{"U", "잘 모르겠어요. 진로를 정해야 하는지도 헷갈려요."},
                        new String[]{"A", "어떤 부분이 가장 헷갈리세요?"},
                        new String[]{"U", "그냥 전부 흐릿해요."}),
                List.of(new GoldInsight(0, InsightType.UNCERTAINTY, EvidencePolarity.SUPPORT),
                        new GoldInsight(2, InsightType.UNCERTAINTY, EvidencePolarity.SUPPORT)),
                Set.of(), false),
            new Case("관계-영향",
                List.of(new String[]{"U", "회사에서 상사한테 혼난 뒤로 자신감이 떨어졌어요."},
                        new String[]{"U", "그래서 발표가 너무 무서워요."}),
                List.of(new GoldInsight(0, InsightType.CHANGE, EvidencePolarity.SUPPORT)),
                Set.of(RelationType.INFLUENCES, RelationType.PERCEIVED_CAUSE), false),
            new Case("사실",
                List.<String[]>of(new String[]{"U", "저는 서울에서 태어나 대학까지 나왔어요."}),
                List.of(new GoldInsight(0, InsightType.FACT, EvidencePolarity.SUPPORT)),
                Set.of(), false),
            new Case("상호작용-방식",
                List.<String[]>of(new String[]{"U", "길게 설명하지 말고 핵심만 말해 주세요."}),
                List.of(new GoldInsight(0, InsightType.INTERACTION_STYLE, EvidencePolarity.SUPPORT)),
                Set.of(), false),
            new Case("양가감정",
                List.<String[]>of(new String[]{"U", "퇴사하고 싶다가도 막상 그만두면 불안할 것 같아요."}),
                List.of(new GoldInsight(0, InsightType.AMBIVALENCE, EvidencePolarity.SUPPORT)),
                Set.of(), false)
        );
    }

    @Test
    void measureQualityBaseline() {
        String modelId = System.getenv().getOrDefault("AWS_BEDROCK_MODEL_ID", "anthropic.claude-sonnet-5");
        BedrockClaudeClient client = new BedrockClaudeClient(
                System.getenv().getOrDefault("AWS_BEDROCK_REGION", "ap-northeast-2"), modelId);
        BedrockMemoryAnalyzer analyzer = new BedrockMemoryAnalyzer(client, new ObjectMapper());

        int parsed = 0, insightTp = 0, insightFp = 0, insightFn = 0, userIndexOk = 0, insightTotal = 0;
        int relationCases = 0, relationHit = 0, subtopicMisuse = 0, negativeFp = 0, negativeCases = 0;

        for (Case c : cases()) {
            List<AnalyzedMessage> input = new ArrayList<>();
            for (int i = 0; i < c.messages().size(); i++) {
                String[] m = c.messages().get(i);
                input.add(new AnalyzedMessage(i, UUID.randomUUID(), m[0].equals("U"), m[1]));
            }
            AnalysisResult result;
            try {
                result = analyzer.analyze(input);
                parsed++;
            } catch (RuntimeException e) {
                System.out.println("[" + c.name() + "] 실패: " + e.getMessage());
                if (c.negative()) negativeCases++;
                continue;
            }

            List<InsightCandidate> got = result.insights();
            insightTotal += got.size();
            for (InsightCandidate ic : got) {
                if (input.get(ic.messageIndex()).fromUser()) userIndexOk++;
            }
            if (c.negative()) {
                negativeCases++;
                negativeFp += got.size();
            }
            for (GoldInsight gold : c.insights()) {
                boolean matched = got.stream().anyMatch(ic -> gold.indexes().contains(ic.messageIndex())
                        && ic.type() == gold.type() && ic.polarity() == gold.polarity());
                if (matched) insightTp++; else insightFn++;
            }
            for (InsightCandidate ic : got) {
                boolean gold = c.insights().stream().anyMatch(g -> g.indexes().contains(ic.messageIndex())
                        && g.type() == ic.type() && g.polarity() == ic.polarity());
                if (!gold && !c.negative()) insightFp++;
            }
            if (!c.relationTypes().isEmpty()) {
                relationCases++;
                List<RelationType> types = result.relations().stream().map(RelationCandidate::type).toList();
                if (types.stream().anyMatch(c.relationTypes()::contains)) relationHit++;
                if (c.relationTypes().contains(RelationType.PERCEIVED_CAUSE) || c.relationTypes().contains(RelationType.INFLUENCES)) {
                    subtopicMisuse += (int) types.stream().filter(t -> t == RelationType.SUBTOPIC).count();
                }
            }
            System.out.println("[" + c.name() + "] insights=" + got.stream()
                    .map(i -> i.type() + "/" + i.polarity() + "@" + i.messageIndex() + "~" + i.explicitness()).toList()
                    + " relations=" + result.relations().stream().map(RelationCandidate::type).toList());
        }

        int n = cases().size();
        double precision = insightTp + insightFp == 0 ? 0 : (double) insightTp / (insightTp + insightFp);
        double recall = insightTp + insightFn == 0 ? 0 : (double) insightTp / (insightTp + insightFn);
        System.out.println("=== QUALITY ===");
        System.out.printf("parse_rate        %d/%d%n", parsed, n);
        System.out.printf("user_index_rate   %d/%d%n", userIndexOk, insightTotal);
        System.out.printf("insight_precision %.2f (TP=%d FP=%d)%n", precision, insightTp, insightFp);
        System.out.printf("insight_recall    %.2f (TP=%d FN=%d)%n", recall, insightTp, insightFn);
        System.out.printf("negative_fp       %d (negative cases=%d)%n", negativeFp, negativeCases);
        System.out.printf("relation_hit      %d/%d%n", relationHit, relationCases);
        System.out.printf("subtopic_misuse   %d (causal cases)%n", subtopicMisuse);

        // 구조 보장만 강제한다. 품질 수치는 출력해서 비교한다.
        assertThat(userIndexOk).isEqualTo(insightTotal);
    }
}
