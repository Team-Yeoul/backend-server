package com.example.metame_backend.domain.diary.infrastructure.ai_client;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("BedrockDiaryAIClient 단위 테스트")
class BedrockDiaryAIClientTest {

    @Mock
    private BedrockClaudeClient bedrockClaudeClient;

    private BedrockDiaryAIClient client;

    @BeforeEach
    void setUp() {
        client = new BedrockDiaryAIClient(bedrockClaudeClient);
    }

    @Nested
    @DisplayName("오늘의 질문 생성")
    class GenerateDailyQuestion {

        @Test
        @DisplayName("Bedrock 응답을 그대로 반환한다")
        void success() {
            given(bedrockClaudeClient.invoke(any(), eq(512))).willReturn("오늘 가장 크게 느낀 감정은 무엇인가요?");

            String question = client.generateDailyQuestion(QuestionType.TIME_CONTEXT, "어제 야근했다");

            assertThat(question).isEqualTo("오늘 가장 크게 느낀 감정은 무엇인가요?");
        }
    }

    @Nested
    @DisplayName("꼬리 질문 생성")
    class GenerateTailQuestion {

        @Test
        @DisplayName("Bedrock 응답을 그대로 반환한다")
        void success() {
            given(bedrockClaudeClient.invoke(any(), anyInt())).willReturn("그 이유는 무엇인가요?");

            String question = client.generateTailQuestion("오늘 기분이 어땠나요?", "좋았다");

            assertThat(question).isEqualTo("그 이유는 무엇인가요?");
        }
    }

    @Nested
    @DisplayName("메타인지 인사이트 생성")
    class GenerateMetacogInsight {

        @Test
        @DisplayName("실제 결과가 없으면 Bedrock을 호출하지 않는다")
        void noActualResult_doesNotCallBedrock() {
            MetacogTrigger trigger = MetacogTrigger.builder()
                    .triggerId(UUID.randomUUID())
                    .recordId(UUID.randomUUID())
                    .domain(MetacogDomain.STUDY)
                    .predictedScore(80).predictedTimeMin(30).predictedSatisfaction(4)
                    .createdAt(LocalDateTime.now())
                    .build();

            String insight = client.generateMetacogInsight(trigger);

            assertThat(insight).isEqualTo("아직 실제 결과가 입력되지 않았습니다.");
        }

        @Test
        @DisplayName("실제 결과가 있으면 Bedrock 응답을 반환한다")
        void withActualResult_returnsBedrockResponse() {
            MetacogTrigger trigger = MetacogTrigger.builder()
                    .triggerId(UUID.randomUUID())
                    .recordId(UUID.randomUUID())
                    .domain(MetacogDomain.STUDY)
                    .predictedScore(80).predictedTimeMin(30).predictedSatisfaction(4)
                    .actualScore(85.0).actualTimeMin(25.0).actualSatisfaction(4.0)
                    .maeScore(5.0).maeTime(5.0).maeSatisfaction(0.0)
                    .createdAt(LocalDateTime.now())
                    .build();
            given(bedrockClaudeClient.invoke(any(), anyInt())).willReturn("예측이 꽤 정확했어요!");

            String insight = client.generateMetacogInsight(trigger);

            assertThat(insight).isEqualTo("예측이 꽤 정확했어요!");
        }
    }
}
