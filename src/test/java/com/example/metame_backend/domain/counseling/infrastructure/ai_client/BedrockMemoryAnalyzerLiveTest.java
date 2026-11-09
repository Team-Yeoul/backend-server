package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalysisResult;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 Bedrock(서울 리전, 기본 모델)을 호출하는 검증. 비용이 들고 자격 증명이 필요하므로
 * LIVE_BEDROCK=true 환경변수가 있을 때만 실행된다. 로컬에서 `aws login` 후 실행한다.
 */
@EnabledIfEnvironmentVariable(named = "LIVE_BEDROCK", matches = "true")
class BedrockMemoryAnalyzerLiveTest {

    private static List<AnalyzedMessage> conversation() {
        return List.of(
                new AnalyzedMessage(0, UUID.randomUUID(), true, "요즘 보고서 마감이 다가오면 항상 전날 밤에 몰아서 해요. 그래도 결과는 괜찮게 나와요."),
                new AnalyzedMessage(1, UUID.randomUUID(), false, "마감 직전에 몰아서 하면 어떤 점이 편하다고 느끼세요?"),
                new AnalyzedMessage(2, UUID.randomUUID(), true, "시작하기 전에 부담이 커서 미루게 되는 것 같아요. 막상 하면 집중이 잘 돼요."),
                new AnalyzedMessage(3, UUID.randomUUID(), true, "사실 완벽하게 준비하고 싶은데 시간이 부족해서 그런 것 같기도 해요."));
    }

    @Test
    void realModelReturnsParseableCandidatesThatRespectTheUserOnlyRule() {
        String region = System.getenv().getOrDefault("AWS_BEDROCK_REGION", "ap-northeast-2");
        String modelId = System.getenv().getOrDefault("AWS_BEDROCK_MODEL_ID", "anthropic.claude-sonnet-5");
        BedrockClaudeClient client = new BedrockClaudeClient(region, modelId);
        BedrockMemoryAnalyzer analyzer = new BedrockMemoryAnalyzer(client, new ObjectMapper());

        List<AnalyzedMessage> input = conversation();
        AnalysisResult result = analyzer.analyze(input);

        System.out.println("=== topics: " + result.topics());
        System.out.println("=== insights: " + result.insights());
        System.out.println("=== relations: " + result.relations());

        // 구조 검증: 파싱이 되었고, 인사이트 근거는 전부 사용자 발화다 (§30)
        assertThat(result.insights()).allSatisfy(insight ->
                assertThat(input.get(insight.messageIndex()).fromUser()).isTrue());
        assertThat(result.topics()).allSatisfy(topic ->
                assertThat(topic.messageIndexes()).allSatisfy(index -> assertThat(index).isBetween(0, input.size() - 1)));
    }
}
