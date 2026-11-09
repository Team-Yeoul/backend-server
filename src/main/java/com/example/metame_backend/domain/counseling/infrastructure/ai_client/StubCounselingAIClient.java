package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub")
public class StubCounselingAIClient implements CounselingAIPort {

    @Override
    public String generateReply(List<Turn> history, ConversationStyle style, List<String> memories) {
        log.warn("[STUB] 상담 AI 미연동 — 고정 답변 반환");
        return "말씀해 주셔서 고마워요. 그 상황에서 가장 크게 느낀 감정은 무엇이었나요?";
    }
}
