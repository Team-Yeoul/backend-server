package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.application.service.BatchAnalysisWorker;
import com.example.metame_backend.domain.counseling.application.service.MemoryAnalysisService;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 분석 플래그에 따른 빈 생성만 검증한다. 전체 컨텍스트는 Bedrock 설정 전체가 필요해서 쓰지 않는다.
 * 플래그가 꺼져 있으면 분석 빈이 없고, 켜져 있으면 분석기와 워커가 연결된다.
 */
class MemoryAnalysisWiringTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(MemoryStorePort.class, () -> mock(MemoryStorePort.class))
            .withBean(ChatBatchRepositoryPort.class, () -> mock(ChatBatchRepositoryPort.class))
            .withBean(ChatSessionRepositoryPort.class, () -> mock(ChatSessionRepositoryPort.class))
            .withBean(ChatMessageRepositoryPort.class, () -> mock(ChatMessageRepositoryPort.class))
            .withBean(TransactionTemplate.class, () -> mock(TransactionTemplate.class))
            .withUserConfiguration(FakeClients.class, BedrockMemoryAnalyzer.class,
                    MemoryAnalysisService.class,
                    BatchAnalysisWorker.class);

    @Test
    void flagOffMeansNoAnalysisBeans() {
        runner.withPropertyValues("ai.memory.analysis.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean(MemoryAnalyzerPort.class);
            assertThat(context).doesNotHaveBean(MemoryAnalysisService.class);
            assertThat(context).doesNotHaveBean(BatchAnalysisWorker.class);
        });
    }

    @Test
    void flagOffIsTheDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(BatchAnalysisWorker.class));
    }

    @Test
    void analysisClassesAreGatedOnTheSameFlag() {
        // 켜졌을 때 빈이 만들어지는 조건은 애노테이션으로 고정한다 (컨텍스트 전체 기동 없이 확인)
        String flag = "ai.memory.analysis.enabled";
        for (Class<?> type : List.of(BedrockMemoryAnalyzer.class, MemoryAnalysisService.class, BatchAnalysisWorker.class)) {
            ConditionalOnProperty condition = type.getAnnotation(ConditionalOnProperty.class);
            assertThat(condition).as(type.getSimpleName()).isNotNull();
            assertThat(condition.name()).containsExactly(flag);
            assertThat(condition.havingValue()).isEqualTo("true");
        }
    }

    @Configuration
    static class FakeClients {
        @Bean
        BedrockClaudeClient bedrockClaudeClient() {
            return mock(BedrockClaudeClient.class);
        }
    }
}
