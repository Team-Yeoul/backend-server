package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalysisResult;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.InsightCandidate;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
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
 * 검증 전용 대화 6개 (2026-11-09). 정답 라벨은 모델을 보기 전에 먼저 적었고, 이 파일로는 튜닝하지 않는다.
 * 개발셋(MemoryAnalysisEvalLiveTest)의 오류를 보고 프롬프트를 고친 뒤, 고치기 전 HEAD와 고친 후 작업 트리를 같은 기준으로 비교하는 데 쓴다.
 * 표본이 6개뿐이라 결과의 신뢰도는 낮다.
 */
@EnabledIfEnvironmentVariable(named = "LIVE_BEDROCK", matches = "true")
class MemoryAnalysisHoldoutLiveTest {

    record Gold(Set<Integer> indexes, InsightType type, EvidencePolarity polarity) {}

    record Case(String name, List<String[]> messages, List<Gold> gold, boolean negative) {}

    static List<Case> cases() {
        return List.of(
            new Case("발표-완벽주의",
                List.of(new String[]{"U", "발표 자료를 만들 때 자꾸 처음부터 다시 고쳐요."},
                        new String[]{"A", "어떤 부분이 가장 마음에 걸리세요?"},
                        new String[]{"U", "완벽하게 해야 한다는 생각 때문에 끝이 안 나요."}),
                List.of(new Gold(Set.of(0, 2), InsightType.PATTERN, EvidencePolarity.SUPPORT)), false),
            new Case("가치-관계",
                List.<String[]>of(new String[]{"U", "저는 솔직한 대화가 관계의 전부라고 생각해요."}),
                List.of(new Gold(Set.of(0), InsightType.VALUE, EvidencePolarity.SUPPORT)), false),
            new Case("변화-운동",
                List.<String[]>of(new String[]{"U", "예전에는 운동을 매일 했는데 요즘은 거의 안 해요."}),
                List.of(new Gold(Set.of(0), InsightType.CHANGE, EvidencePolarity.SUPPORT)), false),
            new Case("사실-거주",
                List.<String[]>of(new String[]{"U", "저는 부산에서 자랐고 지금은 서울에서 일하고 있어요."}),
                List.of(new Gold(Set.of(0), InsightType.FACT, EvidencePolarity.SUPPORT)), false),
            new Case("변화-이직",
                List.<String[]>of(new String[]{"U", "전에는 직장을 옮기고 싶었는데 지금은 아니에요."}),
                List.of(new Gold(Set.of(0), InsightType.CHANGE, EvidencePolarity.SUPPORT)), false),
            new Case("불확실-진로",
                List.<String[]>of(new String[]{"U", "진로를 어떻게 해야 할지 모르겠어요."}),
                List.of(new Gold(Set.of(0), InsightType.UNCERTAINTY, EvidencePolarity.SUPPORT)), false),
            new Case("음식-부정",
                List.of(new String[]{"U", "오늘 점심 뭐 먹을지 고민이네요."},
                        new String[]{"A", "같이 골라 볼까요?"}),
                List.of(), true));
    }

    @Test
    void measureHoldout() {
        String modelId = System.getenv().getOrDefault("AWS_BEDROCK_MODEL_ID", "anthropic.claude-sonnet-5");
        BedrockClaudeClient client = new BedrockClaudeClient(
                System.getenv().getOrDefault("AWS_BEDROCK_REGION", "ap-northeast-2"), modelId);
        BedrockMemoryAnalyzer analyzer = new BedrockMemoryAnalyzer(client, new ObjectMapper());

        int tp = 0, fp = 0, fn = 0, parsed = 0, userIndexOk = 0, insightTotal = 0;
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
                fn += c.gold().size();
                continue;
            }
            List<InsightCandidate> got = result.insights();
            insightTotal += got.size();
            for (InsightCandidate ic : got) {
                if (input.get(ic.messageIndex()).fromUser()) userIndexOk++;
            }
            for (Gold g : c.gold()) {
                boolean matched = got.stream().anyMatch(ic -> g.indexes().contains(ic.messageIndex())
                        && ic.type() == g.type() && ic.polarity() == g.polarity());
                if (matched) tp++; else fn++;
            }
            for (InsightCandidate ic : got) {
                boolean gold = c.gold().stream().anyMatch(g -> g.indexes().contains(ic.messageIndex())
                        && g.type() == ic.type() && g.polarity() == ic.polarity());
                if (!gold) fp++;
            }
            System.out.println("[" + c.name() + "] insights=" + got.stream()
                    .map(i -> i.type() + "/" + i.polarity() + "@" + i.messageIndex() + "~" + i.explicitness()).toList());
        }
        double precision = tp + fp == 0 ? 0 : (double) tp / (tp + fp);
        double recall = tp + fn == 0 ? 0 : (double) tp / (tp + fn);
        System.out.println("=== HOLDOUT ===");
        System.out.printf("parse_rate        %d/%d%n", parsed, cases().size());
        System.out.printf("user_index_rate   %d/%d%n", userIndexOk, insightTotal);
        System.out.printf("insight_precision %.2f (TP=%d FP=%d)%n", precision, tp, fp);
        System.out.printf("insight_recall    %.2f (TP=%d FN=%d)%n", recall, tp, fn);
        assertThat(userIndexOk).isEqualTo(insightTotal);
    }
}
