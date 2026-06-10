package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.domain.Report;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.stream.Collectors;

public record ReportListResponse(
        List<ReportDetailResponse> items,
        long total
) {
    public static ReportListResponse of(Page<Report> page) {
        List<ReportDetailResponse> items = page.getContent().stream()
                .map(ReportDetailResponse::of)
                .collect(Collectors.toList());
        return new ReportListResponse(items, page.getTotalElements());
    }
}
