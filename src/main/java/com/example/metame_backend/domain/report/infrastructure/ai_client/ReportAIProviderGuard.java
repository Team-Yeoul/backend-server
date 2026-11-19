package com.example.metame_backend.domain.report.infrastructure.ai_client;

import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 리포트 AI 프로바이더가 하나도 연결되지 않은 채 기동되는 것을 막는다.
 * ai.provider가 bedrock이나 openai가 아니면(예: stub) 리포트 빈이 없으므로 기동 시점에 명확한 메시지로 실패한다.
 * 대체 콘텐츠(stub)로 돌아가지 않는다. 리포트는 실제 AI 응답이 있을 때만 생성한다.
 */
@Component
public class ReportAIProviderGuard implements InitializingBean {

    private final ObjectProvider<ReportAIPort> reportAIPorts;

    public ReportAIProviderGuard(ObjectProvider<ReportAIPort> reportAIPorts) {
        this.reportAIPorts = reportAIPorts;
    }

    @Override
    public void afterPropertiesSet() {
        if (reportAIPorts.getIfAvailable() == null) {
            throw new IllegalStateException(
                    "리포트 AI 프로바이더가 없습니다. ai.provider를 bedrock 또는 openai로 설정하세요. "
                            + "stub 프로바이더는 리포트에서 지원하지 않습니다.");
        }
    }
}
