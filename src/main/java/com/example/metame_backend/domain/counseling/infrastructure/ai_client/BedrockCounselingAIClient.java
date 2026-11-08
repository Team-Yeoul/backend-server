package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;

@Component
@Primary
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockCounselingAIClient implements CounselingAIPort {

    private final BedrockClaudeClient bedrockClaudeClient;

    @Override
    public String generateReply(List<Turn> history, ConversationStyle style, List<String> memories) {
        String prompt = """
                %s

                [지금까지의 대화]
                %s

                위 대화의 마지막 사용자 메시지에 상담 파트너로서 답변만 출력하세요.
                """.formatted(CounselingPrompt.system(style, memories), CounselingPrompt.transcript(history));
        return bedrockClaudeClient.invoke(prompt, CounselingPrompt.MAX_TOKENS);
    }
}
