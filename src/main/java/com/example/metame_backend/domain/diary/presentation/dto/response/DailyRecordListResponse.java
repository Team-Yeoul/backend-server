package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.presentation.dto.base.DailyRecordDto;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.global.dto.PageInfo;
import org.springframework.data.domain.Page;

import java.util.List;

public record DailyRecordListResponse(
        PageInfo pageInfo,
        List<DailyRecordDto> records
) {
    public static DailyRecordListResponse of(Page<DailyRecordEntity> page) {
        return new DailyRecordListResponse(
                PageInfo.from(page),
                page.getContent().stream().map(DailyRecordDto::from).toList()
        );
    }
}
