package com.example.metame_backend.global.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// 운영에서 AI 기능이 일괄 실패할 때 원인이 키 누락인지 기동 로그만으로 판별할 수 있게 한다 (키 값 자체는 남기지 않는다)
@Slf4j
@Component
public class AiConfigurationReporter {

    private final String provider;
    private final boolean openAiKeyConfigured;
    private final boolean claudeKeyConfigured;

    public AiConfigurationReporter(
            @Value("${ai.provider:openai}") String provider,
            @Value("${ai.openai.api-key:}") String openAiKey,
            @Value("${ai.claude.api-key:}") String claudeKey) {
        this.provider = provider;
        this.openAiKeyConfigured = !openAiKey.isBlank();
        this.claudeKeyConfigured = !claudeKey.isBlank();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void report() {
        log.info("AI provider configured: provider={}, openAiKeyConfigured={}", provider, openAiKeyConfigured);
        if ("openai".equals(provider) && !openAiKeyConfigured) {
            log.error("AI_PROVIDER=openai but OPENAI_API_KEY is empty — every AI feature will fail with EXTERNAL_LLM_FAILED");
        }
        if ("claude".equals(provider) && !claudeKeyConfigured) {
            log.error("AI_PROVIDER=claude but CLAUDE_API_KEY is empty — every AI feature will fail with EXTERNAL_LLM_FAILED");
        }
        if ("stub".equals(provider)) {
            log.warn("AI_PROVIDER=stub — AI features return fixed dummy content");
        }
    }
}
