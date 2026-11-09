package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.TopicSummaryPort;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/** 주제 요약을 저렴한 Haiku로 다시 쓴다. 출현 요약만 보내고 원문 메시지는 보내지 않는다. */
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockTopicSummarizer implements TopicSummaryPort {

    static final int MAX_TOKENS = 300;

    private final BedrockClaudeClient bedrock;
    private final String modelId;

    public BedrockTopicSummarizer(BedrockClaudeClient bedrock,
                                  @Value("${ai.encoder.model-id:anthropic.claude-3-haiku-20240307-v1:0}") String modelId) {
        this.bedrock = bedrock;
        this.modelId = modelId;
    }

    @Override
    public String summarize(String title, List<String> occurrenceSummaries) {
        return bedrock.invoke(prompt(title, occurrenceSummaries), MAX_TOKENS, modelId).strip();
    }

    static String prompt(String title, List<String> occurrenceSummaries) {
        StringBuilder listed = new StringBuilder();
        for (String summary : occurrenceSummaries) {
            listed.append("- ").append(summary).append('\n');
        }
        return """
                아래는 사용자의 한 주제('%s')가 여러 대화에서 나타난 내용입니다.
                이 내용을 하나의 짧은 주제 요약(2문장 이내)으로 다시 쓰세요. 요약 본문만 출력하세요.

                %s
                """.formatted(title, listed);
    }
}
