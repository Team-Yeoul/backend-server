package com.example.metame_backend.domain.metacognition.application.service;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionAIPort;
import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionTagRepositoryPort;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("MetacognitionAnalysisService 테스트")
class MetacognitionAnalysisServiceTest {

    // 2026-11-19 16:00 UTC = 2026-11-20 01:00 KST
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-19T16:00:00Z"), ZoneOffset.UTC);

    @Mock private MetacognitionAIPort metacognitionAIPort;
    @Mock private MetacognitionTagRepositoryPort tagRepository;

    private MetacognitionAnalysisService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new MetacognitionAnalysisService(metacognitionAIPort, tagRepository, CLOCK,
                new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class)));
    }

    @Test
    @DisplayName("기간 종료일을 생략하면 KST 기준 오늘(UTC 날짜와 다를 수 있음)까지 조회한다")
    void defaultEndDateIsKstToday() {
        UUID userId = UUID.randomUUID();
        given(tagRepository.findByUserIdAndRecordCreatedAtBetween(any(), any(), any())).willReturn(List.of());

        service.getUserSummary(userId, null, null);

        verify(tagRepository).findByUserIdAndRecordCreatedAtBetween(userId,
                LocalDate.of(2000, 1, 1).atStartOfDay(),
                LocalDate.of(2026, 11, 20).atTime(LocalTime.MAX));
    }

    @Test
    @DisplayName("태그 교체는 기존 태그를 지운 뒤 새 태그를 저장한다")
    void replaceTagsDeletesThenSaves() {
        UUID userId = UUID.randomUUID();
        UUID recordId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();

        service.replaceTags(userId, recordId, MetacognitionSourceType.DAILY_QUESTION, sourceId, List.of());

        InOrder order = inOrder(tagRepository);
        order.verify(tagRepository).deleteBySourceTypeAndSourceId(MetacognitionSourceType.DAILY_QUESTION, sourceId);
        order.verify(tagRepository).saveAll(userId, recordId, MetacognitionSourceType.DAILY_QUESTION, sourceId, List.of());
    }

    @Test
    @DisplayName("AI 분석이 실패하면 태그 저장소를 건드리지 않아 기존 태그가 그대로 남는다")
    void aiFailure_leavesExistingTagsIntact() {
        given(metacognitionAIPort.analyze(anyString()))
                .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

        assertThatThrownBy(() -> service.analyze("답변"))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(tagRepository);
    }
}
