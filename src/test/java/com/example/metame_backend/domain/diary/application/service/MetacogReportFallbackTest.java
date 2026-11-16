package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse.InsightSource;
import com.example.metame_backend.domain.diary.support.FakeMetacogTriggerRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/** AI 인사이트 실패 시 결정적 대체 문구로 응답하는지, 편차와 DB 상태가 영향받지 않는지 검증한다. */
@ExtendWith(MockitoExtension.class)
@DisplayName("리포트 AI 인사이트 실패 대체 응답")
class MetacogReportFallbackTest {

    @Mock private DailyRecordRepositoryPort dailyRecords;
    @Mock private DiaryAIPort diaryAI;

    private FakeMetacogTriggerRepository repo;
    private MetacogTriggerService service;
    private final UUID owner = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repo = new FakeMetacogTriggerRepository();
        service = new MetacogTriggerService(repo, dailyRecords, diaryAI, Clock.systemUTC());
    }

    private MetacogTrigger completed(double actualScore, double actualTime, double actualSat) {
        MetacogTrigger t = repo.save(MetacogTrigger.builder()
                .userId(owner).recordId(UUID.randomUUID()).domain(MetacogDomain.STUDY)
                .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0)
                .createdAt(LocalDateTime.now()).build());
        return repo.save(t.submitResult(actualScore, actualTime, actualSat));
    }

    private MetacogTrigger predicted() {
        return repo.save(MetacogTrigger.builder()
                .userId(owner).recordId(UUID.randomUUID()).domain(MetacogDomain.STUDY)
                .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0)
                .createdAt(LocalDateTime.now()).build());
    }

    @Nested
    @DisplayName("AI 실패 시")
    class AiFailure {

        @Test
        @DisplayName("예외가 나면 편차는 그대로 정확히 반환하고 대체 문구와 FALLBACK 출처를 준다")
        void exceptionFallsBack() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willThrow(new RuntimeException("bedrock timeout"));

            MetacogTriggerReportResponse r = service.getMetacogTriggerReport(owner, t.getTriggerId());

            assertThat(r.insightSource()).isEqualTo(InsightSource.FALLBACK);
            assertThat(r.insight()).contains("점수 편차 +10.0점").contains("소요 시간 편차 +25.0%").contains("만족도 편차 -10.0점");
            assertThat(r.deviation().scorePts()).isEqualTo(10.0);
            assertThat(r.deviation().timePct()).isEqualTo(25.0);
            assertThat(r.deviation().satisfactionPts()).isEqualTo(-10.0);
        }

        @Test
        @DisplayName("AI가 null을 주면 대체 문구로 응답한다")
        void nullFallsBack() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willReturn(null);

            MetacogTriggerReportResponse r = service.getMetacogTriggerReport(owner, t.getTriggerId());

            assertThat(r.insightSource()).isEqualTo(InsightSource.FALLBACK);
            assertThat(r.insight()).isNotBlank();
        }

        @Test
        @DisplayName("AI가 공백 문자열을 주면 빈 인사이트를 내보내지 않고 대체 문구로 응답한다")
        void blankFallsBack() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willReturn("   ");

            MetacogTriggerReportResponse r = service.getMetacogTriggerReport(owner, t.getTriggerId());

            assertThat(r.insightSource()).isEqualTo(InsightSource.FALLBACK);
            assertThat(r.insight()).doesNotContain("   ").isNotBlank();
        }

        @Test
        @DisplayName("결과가 아직 없는 트리거는 안내 문구로 대체하고 편차는 null이다")
        void predictedFallsBackToPendingMessage() {
            MetacogTrigger t = predicted();
            given(diaryAI.generateMetacogInsight(any())).willThrow(new RuntimeException("down"));

            MetacogTriggerReportResponse r = service.getMetacogTriggerReport(owner, t.getTriggerId());

            assertThat(r.insightSource()).isEqualTo(InsightSource.FALLBACK);
            assertThat(r.insight()).isEqualTo("아직 실제 결과가 입력되지 않았습니다.");
            assertThat(r.deviation()).isNull();
        }

        @Test
        @DisplayName("대체 문구는 같은 입력에 대해 항상 같은 값이다(결정적)")
        void fallbackIsDeterministic() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willThrow(new RuntimeException("down"));

            String first = service.getMetacogTriggerReport(owner, t.getTriggerId()).insight();
            String second = service.getMetacogTriggerReport(owner, t.getTriggerId()).insight();

            assertThat(second).isEqualTo(first);
        }

        @Test
        @DisplayName("AI 실패는 DB 상태를 바꾸지 않는다(조회 전후 동일)")
        void failureDoesNotMutateState() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willThrow(new RuntimeException("down"));

            service.getMetacogTriggerReport(owner, t.getTriggerId());

            MetacogTrigger after = repo.findById(t.getTriggerId()).orElseThrow();
            assertThat(after.getStatus()).isEqualTo(TriggerStatus.COMPLETED);
            assertThat(after.getActualScore()).isEqualTo(90.0);
            assertThat(after.getActualTimeMin()).isEqualTo(75.0);
            assertThat(after.getActualSatisfaction()).isEqualTo(60.0);
        }
    }

    @Nested
    @DisplayName("AI 성공 시")
    class AiSuccess {

        @Test
        @DisplayName("AI 인사이트를 그대로 쓰고 출처는 AI다")
        void aiInsightUsed() {
            MetacogTrigger t = completed(90.0, 75.0, 60.0);
            given(diaryAI.generateMetacogInsight(any())).willReturn("AI 문장");

            MetacogTriggerReportResponse r = service.getMetacogTriggerReport(owner, t.getTriggerId());

            assertThat(r.insight()).isEqualTo("AI 문장");
            assertThat(r.insightSource()).isEqualTo(InsightSource.AI);
        }
    }

    @Nested
    @DisplayName("소유권")
    class Ownership {

        @Test
        @DisplayName("다른 사용자의 트리거는 AI를 호출하기 전에 404로 막힌다")
        void otherUserNotFoundBeforeAi() {
            MetacogTrigger t = repo.save(MetacogTrigger.builder()
                    .userId(UUID.randomUUID()).recordId(UUID.randomUUID()).domain(MetacogDomain.STUDY)
                    .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0)
                    .createdAt(LocalDateTime.now()).build());

            assertThatThrownBy(() -> service.getMetacogTriggerReport(owner, t.getTriggerId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        }
    }
}
