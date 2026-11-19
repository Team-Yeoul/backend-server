package com.example.metame_backend.domain.report.infrastructure.ai_client;

import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ReportAIProviderGuard 테스트")
class ReportAIProviderGuardTest {

    @Test
    @DisplayName("리포트 AI 프로바이더가 없으면 기동 시점에 명확한 메시지로 실패한다 (stub으로 대체하지 않는다)")
    @SuppressWarnings("unchecked")
    void missingProvider_failsFastWithClearMessage() {
        ObjectProvider<ReportAIPort> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> new ReportAIProviderGuard(provider).afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ai.provider");
    }

    @Test
    @DisplayName("프로바이더가 있으면 기동을 막지 않는다")
    @SuppressWarnings("unchecked")
    void presentProvider_passes() {
        ObjectProvider<ReportAIPort> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mock(ReportAIPort.class));

        assertThatCode(() -> new ReportAIProviderGuard(provider).afterPropertiesSet()).doesNotThrowAnyException();
    }
}
