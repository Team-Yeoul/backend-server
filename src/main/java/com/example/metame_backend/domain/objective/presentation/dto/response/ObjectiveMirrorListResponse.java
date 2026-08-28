package com.example.metame_backend.domain.objective.presentation.dto.response;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.presentation.dto.base.ObjectiveMirrorDto;
import com.example.metame_backend.global.dto.PageInfo;
import org.springframework.data.domain.Page;

import java.util.List;

public record ObjectiveMirrorListResponse(
        PageInfo pageInfo,
        List<ObjectiveMirrorDto> mirrors
) {
    public static ObjectiveMirrorListResponse of(Page<ObjectiveMirror> page) {
        List<ObjectiveMirrorDto> mirrors = page.getContent().stream()
                .map(ObjectiveMirrorDto::from)
                .toList();
        return new ObjectiveMirrorListResponse(PageInfo.from(page), mirrors);
    }
}
