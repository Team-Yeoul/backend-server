package com.example.metame_backend.domain.dictionary.presentation.dto.response;

import com.example.metame_backend.domain.dictionary.presentation.dto.base.UserMonsterDto;
import com.example.metame_backend.global.dto.PageInfo;

import java.util.List;

public record UserMonsterListResponse(
        PageInfo pageInfo,
        long totalCount,
        List<UserMonsterDto> monsters
) {
}
