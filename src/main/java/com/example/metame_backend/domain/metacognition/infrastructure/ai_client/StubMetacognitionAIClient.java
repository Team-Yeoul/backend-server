package com.example.metame_backend.domain.metacognition.infrastructure.ai_client;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionAIPort;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionRuleAnalyzer;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub")
public class StubMetacognitionAIClient implements MetacognitionAIPort {

    private final MetacognitionRuleAnalyzer ruleAnalyzer;

    @Override
    public List<MetacognitionTag> analyze(String text) {
        return ruleAnalyzer.analyze(text);
    }
}
