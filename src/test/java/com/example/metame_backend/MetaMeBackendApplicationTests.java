package com.example.metame_backend;

import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class MetaMeBackendApplicationTests {

    // report 도메인 미완성 — JPA 구현체가 없어 Mock으로 대체
    @MockitoBean
    ReportRepositoryPort reportRepositoryPort;

    @Test
    void contextLoads() {
    }
}
