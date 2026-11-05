package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("BedrockObjectiveAIClient 단위 테스트 (Claude·Flow Mock)")
class BedrockObjectiveAIClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String FLOW_ID = "A34MVR82SN";
    private static final String ALIAS_ID = "WVMYD4YU9M";
    private static final String ORIGINAL = "팀장이 또 내 보고서를 무시했다. 나만 늘 손해 보는 것 같다.";
    private static final String CLAUDE_JSON = """
            {"objective_fact": "사용자는 팀장이 보고서를 검토하지 않았다고 기록했다.",
             "tag_counts": {"EXTERNAL_BLAME": 2, "OVERGENERALIZATION": 1, "NOT_A_TAG": 3, "SELF_BLAME": 0}}
            """;
    private static final String LEGACY_FACT = "사용자는 팀장이 보고서를 검토하지 않았다고 기록했다.";
    private static final String FLOW_FACT = "사용자는 팀장이 보고서에 답하지 않았다고 기록했다.";
    private static final Map<MonsterCode, Integer> LEGACY_TAGS =
            Map.of(MonsterCode.EXTERNAL_BLAME, 2, MonsterCode.OVERGENERALIZATION, 1);

    @Mock private BedrockClaudeClient bedrockClaudeClient;
    @Mock private BedrockFlowClient bedrockFlowClient;

    private BedrockObjectiveAIClient client(boolean flowEnabled) {
        return new BedrockObjectiveAIClient(bedrockClaudeClient, MAPPER, bedrockFlowClient, flowEnabled, FLOW_ID, ALIAS_ID);
    }

    private void claudeReturns(String raw) {
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willReturn(raw);
    }

    private void claudeFails() {
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willThrow(new IllegalStateException("Bedrock error"));
    }

    private void flowReturns(String json) throws Exception {
        given(bedrockFlowClient.invoke(eq(FLOW_ID), eq(ALIAS_ID), any())).willReturn(MAPPER.readTree(json));
    }

    private static String output(String observation, boolean factPreserved, String monsterMapping) {
        return "{\"objective_observation\": %s, \"fact_preserved\": %s, \"monster_mapping\": %s}".formatted(
                observation == null ? "null" : "\"" + observation + "\"", factPreserved, monsterMapping);
    }

    private static String flow(String validation, String finalOutput, String correctedOutput) {
        return "{\"validation\": \"%s\", \"errors\": [], \"final_output\": %s, \"corrected_output\": %s}"
                .formatted(validation, finalOutput, correctedOutput);
    }

    private static String pass(String observation) {
        return flow("PASS", output(observation, true, "null"), "null");
    }

    private static Map<MonsterCode, Integer> stubTags() {
        return new StubObjectiveAIClient().analyze(ORIGINAL).tagOccurrences();
    }

    @Nested
    @DisplayName("Flow 비활성화 (기존 경로)")
    class FlowDisabled {

        @Test
        @DisplayName("Claude 결과의 객관화 문장과 알려진 태그(1회 이상)만 반환하고 Flow는 호출하지 않는다")
        void usesClaudeOnly() {
            claudeReturns(CLAUDE_JSON);

            ObjectiveAnalysisResult result = client(false).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isEqualTo(LEGACY_FACT);
            assertThat(result.tagOccurrences()).isEqualTo(LEGACY_TAGS);
            verify(bedrockClaudeClient).invoke(contains(ORIGINAL), eq(800));
            verifyNoInteractions(bedrockFlowClient);
        }

        @Test
        @DisplayName("코드펜스로 감싼 Claude 응답도 해석한다")
        void parsesCodeFence() {
            claudeReturns("```json\n" + CLAUDE_JSON + "\n```");
            assertThat(client(false).analyze(ORIGINAL).tagOccurrences()).isEqualTo(LEGACY_TAGS);
        }

        // 수정 전: Stub의 '관찰된 사실: '+원문이 객관화 결과로 반환됐다 (결함 재현 테스트였음)
        @Test
        @DisplayName("Claude 응답이 JSON이 아니면 객관화 문장은 없음(null)으로, 태그는 Stub 키워드 집계로 대체한다")
        void invalidJson_noFactStubTags() {
            claudeReturns("분석할 수 없습니다");

            ObjectiveAnalysisResult result = client(false).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isNull();
            assertThat(result.tagOccurrences()).isEqualTo(stubTags());
        }

        // 수정 전: 사용자 원문이 그대로 objective_fact가 됐다 (결함 재현 테스트였음)
        @Test
        @DisplayName("Claude 응답에 objective_fact가 없으면 원문 대신 null을 돌려주고 태그는 유지한다")
        void missingObjectiveFact_noFact() {
            claudeReturns("{\"tag_counts\": {\"EXTERNAL_BLAME\": 1}}");

            ObjectiveAnalysisResult result = client(false).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isNull();
            assertThat(result.tagOccurrences()).isEqualTo(Map.of(MonsterCode.EXTERNAL_BLAME, 1));
        }

        @Test
        @DisplayName("Claude 문장에 원문에 없는 숫자가 있으면 문장을 쓰지 않는다(null)")
        void claudeFactFailingGuard_noFact() {
            claudeReturns("{\"objective_fact\": \"사용자는 팀장이 보고서를 3번 무시했다고 기록했다.\", \"tag_counts\": {}}");

            assertThat(client(false).analyze(ORIGINAL).objectiveFact()).isNull();
        }
    }

    @Nested
    @DisplayName("Flow 활성화")
    class FlowEnabled {

        @Test
        @DisplayName("Flow를 먼저 호출하고, PASS 문장을 쓰며, 몬스터 태그는 Claude 결과를 유지한다. 입력은 원문 그대로다")
        void pass_flowFirstKeepsClaudeTags() throws Exception {
            flowReturns(pass(FLOW_FACT));
            claudeReturns(CLAUDE_JSON);

            ObjectiveAnalysisResult result = client(true).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isEqualTo(FLOW_FACT);
            assertThat(result.tagOccurrences()).isEqualTo(LEGACY_TAGS);
            InOrder order = inOrder(bedrockFlowClient, bedrockClaudeClient);
            order.verify(bedrockFlowClient).invoke(FLOW_ID, ALIAS_ID, ORIGINAL);
            order.verify(bedrockClaudeClient).invoke(anyString(), eq(800));
        }

        @Test
        @DisplayName("FAIL이고 final_output이 corrected_output과 같으면 수정된 Flow 문장을 쓴다")
        void failWithMatchingCorrection_usesFlow() throws Exception {
            String corrected = output("사용자는 보고서 검토 결과를 받지 못했다고 기록했다.", true, "null");
            flowReturns(flow("FAIL", corrected, corrected));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact())
                    .isEqualTo("사용자는 보고서 검토 결과를 받지 못했다고 기록했다.");
        }

        // 수정 전: 불일치를 거르지 않고 final_output을 썼다 (결함 재현 테스트였음)
        @Test
        @DisplayName("FAIL인데 final_output과 corrected_output이 다르면 Flow 문장을 버리고 Claude 문장을 쓴다")
        void failWithMismatch_usesClaude() throws Exception {
            flowReturns(flow("FAIL", output("최종 문장", true, "null"), output("다른 문장", true, "null")));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact()).isEqualTo(LEGACY_FACT);
        }

        @Test
        @DisplayName("FAIL인데 corrected_output이 없으면 Flow 문장을 버린다")
        void failWithoutCorrection_usesClaude() throws Exception {
            flowReturns(flow("FAIL", output(FLOW_FACT, true, "null"), "null"));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact()).isEqualTo(LEGACY_FACT);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "UNKNOWN_VALIDATION",
                "BLANK_OBSERVATION",
                "NULL_OBSERVATION",
                "FACT_NOT_PRESERVED",
                "MONSTER_MAPPING_NOT_NULL",
                "MONSTER_MAPPING_MISSING",
                "NO_FINAL_OUTPUT"
        })
        @DisplayName("검증값이나 필수 출력이 잘못되면 Claude 문장을 쓰고 태그도 유지한다 (monster_mapping 누락도 거부)")
        void invalidFlowOutput_usesClaude(String kind) throws Exception {
            String json = switch (kind) {
                case "UNKNOWN_VALIDATION" -> flow("MAYBE", output(FLOW_FACT, true, "null"), "null");
                case "BLANK_OBSERVATION" -> pass("  ");
                case "NULL_OBSERVATION" -> flow("PASS", output(null, true, "null"), "null");
                case "FACT_NOT_PRESERVED" -> flow("PASS", output(FLOW_FACT, false, "null"), "null");
                case "MONSTER_MAPPING_NOT_NULL" -> flow("PASS", output(FLOW_FACT, true, "{\"EXTERNAL_BLAME\": 1}"), "null");
                case "MONSTER_MAPPING_MISSING" -> flow("PASS",
                        "{\"objective_observation\":\"" + FLOW_FACT + "\",\"fact_preserved\":true}", "null");
                default -> "{\"validation\":\"PASS\"}";
            };
            flowReturns(json);
            claudeReturns(CLAUDE_JSON);

            ObjectiveAnalysisResult result = client(true).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isEqualTo(LEGACY_FACT);
            assertThat(result.tagOccurrences()).isEqualTo(LEGACY_TAGS);
        }

        @Test
        @DisplayName("Flow 호출 예외(타임아웃 등)면 Claude 문장과 태그를 쓴다")
        void flowException_usesClaude() {
            given(bedrockFlowClient.invoke(eq(FLOW_ID), eq(ALIAS_ID), any())).willThrow(new IllegalStateException(
                    "Bedrock Flow invocation timed out after 90s", new java.util.concurrent.TimeoutException()));
            claudeReturns(CLAUDE_JSON);

            ObjectiveAnalysisResult result = client(true).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isEqualTo(LEGACY_FACT);
            assertThat(result.tagOccurrences()).isEqualTo(LEGACY_TAGS);
        }

        // 수정 전: Claude가 실패하면 Flow를 시도하지 않고 Stub 결과로 떨어졌다 (결함 재현 테스트였음)
        @Test
        @DisplayName("Claude 분석이 실패해도 Flow 문장을 쓰고, 태그는 Stub 키워드 집계로 대체한다")
        void claudeFailure_stillUsesFlow() throws Exception {
            flowReturns(pass(FLOW_FACT));
            claudeFails();

            ObjectiveAnalysisResult result = client(true).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isEqualTo(FLOW_FACT);
            assertThat(result.tagOccurrences()).isEqualTo(stubTags());
        }

        @Test
        @DisplayName("Flow와 Claude가 모두 실패하면 객관화 문장은 null이다 (원문·Stub 문장으로 대체하지 않음)")
        void bothFail_noFact() {
            given(bedrockFlowClient.invoke(eq(FLOW_ID), eq(ALIAS_ID), any()))
                    .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));
            claudeFails();

            ObjectiveAnalysisResult result = client(true).analyze(ORIGINAL);

            assertThat(result.objectiveFact()).isNull();
            assertThat(result.tagOccurrences()).isEqualTo(stubTags());
        }

        // 수정 전: fact_preserved=true면 원문에 없는 수량('세 번째')이 추가돼도 그대로 저장됐다 (결함 재현 테스트였음)
        @Test
        @DisplayName("fact_preserved=true여도 원문에 없는 수량이 추가되면 Flow 문장을 버리고 Claude 문장을 쓴다")
        void addedQuantity_rejectedDespiteFactPreserved() throws Exception {
            flowReturns(pass("사용자는 팀장이 보고서를 세 번째로 무시했다고 기록했다."));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact()).isEqualTo(LEGACY_FACT);
        }

        @Test
        @DisplayName("fact_preserved=true여도 원문에 없는 영문 고유명사가 추가되면 Flow 문장을 버린다")
        void addedLatinProperNoun_rejected() throws Exception {
            flowReturns(pass("사용자는 Slack에서 팀장이 보고서를 무시했다고 기록했다."));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact()).isEqualTo(LEGACY_FACT);
        }

        @Test
        @DisplayName("[한계] 원문에 없는 한글 상황(회의 중, 동료 앞에서)이 추가되면 백엔드는 감지하지 못한다")
        void addedHangulContextNotDetected() throws Exception {
            flowReturns(pass("사용자는 회의 중 동료 앞에서 팀장이 보고서를 무시했다고 기록했다."));
            claudeReturns(CLAUDE_JSON);

            assertThat(client(true).analyze(ORIGINAL).objectiveFact())
                    .isEqualTo("사용자는 회의 중 동료 앞에서 팀장이 보고서를 무시했다고 기록했다.");
        }
    }
}
