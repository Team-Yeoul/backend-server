package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import com.example.metame_backend.global.dto.PageInfo;
import org.springframework.data.domain.Page;

import java.util.List;

public record ReportListResponse(
        PageInfo pageInfo,
        List<ReportDetailResponse> reports
) {
    public static ReportListResponse of(Page<ReportEntity> page) {
        return new ReportListResponse(
                PageInfo.from(page),
                page.getContent().stream().map(ReportDetailResponse::of).toList()
        );
    }
}
