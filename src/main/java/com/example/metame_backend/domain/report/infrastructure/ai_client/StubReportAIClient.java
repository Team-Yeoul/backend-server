package com.example.metame_backend.domain.report.infrastructure.ai_client;

import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import com.example.metame_backend.domain.report.domain.ReportType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub")
public class StubReportAIClient implements ReportAIPort {

    @Override
    public Map<String, Object> generateReportContent(
            ReportType reportType,
            LocalDate targetStartDate,
            LocalDate targetEndDate,
            Map<String, Object> periodSummaryComputed,
            Map<String, Object> objectiveCatalog
    ) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("version", 1);
        content.put("period_summary", periodSummaryComputed);
        content.put("cumulative_state", Map.of());
        content.put("comparison", Map.of(
                "vs_previous", Map.of("accuracy_delta", 0.0, "record_count_delta", 0, "new_monsters", objectiveCatalog.get("monster_candidates")),
                "vs_origin", Map.of("first_sentence", "", "now_summary", "", "accuracy_delta", 0.0)
        ));
        content.put("narrative", Map.of(
                "headline", switch (reportType) {
                    case WEEK -> "이번 주 자기이해";
                    case MONTH -> "이번 달 자기이해";
                    case MY_REPORT -> "나의 현재 흐름";
                    case OBJECTIVE_FEEDBACK -> "객관화 피드백";
                },
                "body", "기록과 객관화 결과를 바탕으로 자기 이해 흐름을 정리했습니다."
        ));
        content.put("objective_catalog", objectiveCatalog);
        content.put("generated_by", "stub-report-ai");
        content.put("target_start_date", targetStartDate.toString());
        content.put("target_end_date", targetEndDate.toString());
        return content;
    }
}
