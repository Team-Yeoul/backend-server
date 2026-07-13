package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.presentation.dto.base.ReportDto;
import com.example.metame_backend.global.dto.PageInfo;
import org.springframework.data.domain.Page;

import java.util.List;

public record ReportListResponse(
        PageInfo pageInfo,
        List<ReportDto> reports
) {
    public static ReportListResponse of(Page<Report> page) {
        List<ReportDto> reports = page.getContent().stream()
                .map(ReportDto::from)
                .toList();
        return new ReportListResponse(PageInfo.from(page), reports);
    }
}
