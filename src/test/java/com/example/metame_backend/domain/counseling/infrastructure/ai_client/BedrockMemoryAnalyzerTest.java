package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.InsightCandidate;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BedrockMemoryAnalyzerTest {

    @Mock BedrockClaudeClient bedrock;
    BedrockMemoryAnalyzer analyzer;

    @org.junit.jupiter.api.BeforeEach
    void setup() {
        analyzer = new BedrockMemoryAnalyzer(bedrock, new ObjectMapper());
    }

    private static List<AnalyzedMessage> messages() {
        return List.of(
                new AnalyzedMessage(0, UUID.randomUUID(), true, "요즘 자꾸 미뤄요"),
                new AnalyzedMessage(1, UUID.randomUUID(), false, "어떤 일을 미루나요?"),
                new AnalyzedMessage(2, UUID.randomUUID(), true, "보고서요"));
    }

    @Test
    void parsesAllThreeKindsOfCandidates() {
        String json = """
                {"topics":[{"title":"미루기","summary":"마감 전 미룸","messageIndexes":[0,2]}],
                 "insights":[{"type":"PATTERN","content":"마감 직전에 몰아서 한다","polarity":"SUPPORT","explicitness":0.8,"messageIndex":2}],
                 "relations":[{"fromTitle":"미루기","toTitle":"불안","type":"INFLUENCES","confidence":0.6,"summary":"불안이 미루게 함"}]}
                """;

        var result = analyzer.parse(json, 3);

        assertThat(result.topics()).hasSize(1);
        assertThat(result.topics().get(0).messageIndexes()).containsExactly(0, 2);
        assertThat(result.insights()).singleElement().satisfies(i -> {
            assertThat(i.type()).isEqualTo(InsightType.PATTERN);
            assertThat(i.polarity()).isEqualTo(EvidencePolarity.SUPPORT);
            assertThat(i.explicitness()).isEqualTo(0.8);
            assertThat(i.messageIndex()).isEqualTo(2);
        });
        assertThat(result.relations()).singleElement()
                .satisfies(r -> assertThat(r.type()).isEqualTo(RelationType.INFLUENCES));
    }

    @Test
    void unknownInsightTypeIsDroppedButOthersKept() {
        String json = """
                {"insights":[
                  {"type":"PIRATE","content":"x","polarity":"SUPPORT","explicitness":1,"messageIndex":0},
                  {"type":"FACT","content":"30대 직장인","polarity":"SUPPORT","explicitness":1,"messageIndex":0}]}
                """;

        assertThat(analyzer.parse(json, 3).insights()).singleElement()
                .satisfies(i -> assertThat(i.type()).isEqualTo(InsightType.FACT));
    }

    @Test
    void outOfRangeIndexesAreDropped() {
        String json = """
                {"topics":[{"title":"t","summary":"s","messageIndexes":[0,9,-1]}],
                 "insights":[{"type":"FACT","content":"c","polarity":"SUPPORT","explicitness":1,"messageIndex":3}]}
                """;

        var result = analyzer.parse(json, 3);

        assertThat(result.topics().get(0).messageIndexes()).containsExactly(0);
        assertThat(result.insights()).isEmpty();
    }

    @Test
    void explicitnessAndConfidenceAreClamped() {
        String json = """
                {"insights":[{"type":"FACT","content":"c","polarity":"OPPOSE","explicitness":7,"messageIndex":0}],
                 "relations":[{"fromTitle":"a","toTitle":"b","type":"RELATED","confidence":-3,"summary":""}]}
                """;

        var result = analyzer.parse(json, 1);

        assertThat(result.insights().get(0).explicitness()).isEqualTo(1.0);
        assertThat(result.relations().get(0).confidence()).isEqualTo(0.0);
    }

    @Test
    void blankTitlesAndContentAreSkipped() {
        String json = """
                {"topics":[{"title":"  ","summary":"s","messageIndexes":[0]}],
                 "insights":[{"type":"FACT","content":"  ","polarity":"SUPPORT","explicitness":1,"messageIndex":0}],
                 "relations":[{"fromTitle":"a","toTitle":"","type":"RELATED","confidence":1,"summary":""}]}
                """;

        var result = analyzer.parse(json, 1);

        assertThat(result.topics()).isEmpty();
        assertThat(result.insights()).isEmpty();
        assertThat(result.relations()).isEmpty();
    }

    @Test
    void codeFencedJsonIsAccepted() {
        String fenced = "```json\n{\"topics\":[],\"insights\":[],\"relations\":[]}\n```";

        var result = analyzer.parse(fenced, 1);

        assertThat(result.topics()).isEmpty();
    }

    @Test
    void proseAroundTheJsonObjectIsIgnored() {
        String wrapped = "분석 결과입니다.\n{\"topics\":[],\"insights\":[],\"relations\":[]}\n이상입니다.";

        assertThat(analyzer.parse(wrapped, 1).insights()).isEmpty();
    }

    @Test
    void insightWithoutVerbatimQuoteIsDroppedWhenMessagesAreKnown() {
        String json = """
                {"insights":[
                  {"type":"FACT","content":"A","quote":"보고서요","polarity":"SUPPORT","explicitness":1,"messageIndex":2},
                  {"type":"FACT","content":"B","quote":"전혀 없는 말","polarity":"SUPPORT","explicitness":1,"messageIndex":0},
                  {"type":"FACT","content":"C","quote":"","polarity":"SUPPORT","explicitness":1,"messageIndex":0}]}
                """;

        var result = analyzer.parse(json, messages());

        assertThat(result.insights()).singleElement().satisfies(i -> assertThat(i.content()).isEqualTo("A"));
    }

    @Test
    void quoteOnAssistantMessageNeverGroundsAnInsight() {
        String json = """
                {"insights":[{"type":"FACT","content":"X","quote":"어떤 일을 미루나요?","polarity":"SUPPORT","explicitness":1,"messageIndex":1}]}
                """;

        assertThat(analyzer.parse(json, messages()).insights()).isEmpty();
    }

    @Test
    void malformedJsonFailsSoTheBatchIsRetried() {
        assertThatThrownBy(() -> analyzer.parse("이것은 JSON이 아닙니다", 1))
                .isInstanceOf(IllegalStateException.class);
    }

    // 모델 응답에는 사용자 발화가 들어 있을 수 있으므로 예외 메시지에 응답 내용이 들어가면 안 된다
    @Test
    void malformedJsonErrorMessageCarriesOnlyTheLengthNotTheResponseText() {
        String secret = "사용자가 털어놓은 민감한 발화 내용";

        assertThatThrownBy(() -> analyzer.parse(secret, 1))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(e -> {
                    assertThat(e.getMessage()).doesNotContain(secret);
                    assertThat(e.getMessage()).contains("길이=" + secret.length());
                });
    }

    @Test
    void nonObjectJsonFails() {
        assertThatThrownBy(() -> analyzer.parse("[1,2,3]", 1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void emptyTranscriptNeverCallsTheModel() {
        assertThat(analyzer.analyze(List.of()).insights()).isEmpty();
        verify(bedrock, never()).invoke(anyString(), anyInt());
    }

    @Test
    void promptLabelsRolesAndIndexesSoEvidenceCanBeTraced() {
        given(bedrock.invoke(anyString(), anyInt())).willReturn("{}");

        analyzer.analyze(messages());

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(bedrock).invoke(prompt.capture(), org.mockito.ArgumentMatchers.eq(BedrockMemoryAnalyzer.MAX_TOKENS));
        assertThat(prompt.getValue())
                .contains("[0] 사용자: 요즘 자꾸 미뤄요")
                .contains("[1] 상담 파트너: 어떤 일을 미루나요?")
                .contains("[2] 사용자: 보고서요")
                .contains("\"사용자\" 발화의 인덱스입니다")
                .contains("PATTERN");
    }

    @Test
    void onlyTheMostExplicitInsightSurvivesWhenOneUtteranceYieldsSeveral() {
        // 프롬프트 규칙 3(발화당 최대 1개)을 모델이 어기는 경우를 코드에서 막는다
        String json = """
                {"topics":[],
                 "insights":[
                   {"type":"VALUE","content":"가족을 중요하게 여김","polarity":"SUPPORT","explicitness":1.0,"messageIndex":0,"quote":"요요"},
                   {"type":"PATTERN","content":"주말마다 집에 감","polarity":"SUPPORT","explicitness":0.9,"messageIndex":0,"quote":"요요"}],
                 "relations":[]}
                """;
        List<AnalyzedMessage> input = List.of(new AnalyzedMessage(0, UUID.randomUUID(), true, "요요"));

        var result = analyzer.parse(json, input);

        assertThat(result.insights()).singleElement()
                .satisfies(i -> assertThat(i.type())
                        .isEqualTo(com.example.metame_backend.domain.counseling.domain.analysis.InsightType.VALUE));
    }

    @Test
    void keepsOneInsightPerUtteranceAndAllInsightsOnDifferentUtterances() {
        var kept = BedrockMemoryAnalyzer.keepOnePerUtterance(List.of(
                new InsightCandidate(InsightType.FACT, "a", EvidencePolarity.SUPPORT, 0.5, 0),
                new InsightCandidate(InsightType.PATTERN, "b", EvidencePolarity.SUPPORT, 0.5, 0),
                new InsightCandidate(InsightType.VALUE, "c", EvidencePolarity.SUPPORT, 0.3, 1)));

        // 같은 명시성이면 먼저 나온 것을 남기고, 다른 발화의 인사이트는 그대로 둔다
        assertThat(kept).extracting(InsightCandidate::content).containsExactly("a", "c");
    }

    @Test
    void batchSummaryFromTheSameCallIsKeptAndCapped() {
        var result = BedrockMemoryAnalyzer.summaryOf("  운동 습관을 고민 중이다.  ");
        assertThat(result).isEqualTo("운동 습관을 고민 중이다.");
        assertThat(BedrockMemoryAnalyzer.summaryOf("가".repeat(600))).hasSize(500);
        assertThat(BedrockMemoryAnalyzer.summaryOf(null)).isEmpty();
    }
}
