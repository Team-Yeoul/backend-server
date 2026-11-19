package com.example.metame_backend;

import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class MetaMeBackendApplicationTests {

    // report 도메인 미완성 — JPA 구현체가 없어 Mock으로 대체
    @MockitoBean
    ReportRepositoryPort reportRepositoryPort;

    // 테스트 설정은 ai.provider=stub이라 리포트 AI 프로바이더 빈이 없다. 기동용으로만 Mock을 둔다(stub 구현은 두지 않는다).
    @MockitoBean
    ReportAIPort reportAIPort;

    @Test
    void contextLoads() {
    }
}
