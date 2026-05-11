package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.NicknameDto;
import com.example.metame_backend.global.dto.PageInfo;

import java.util.List;

/**
 * API 스키마: NicknameListResponse (User_Aggregate/Response)
 */
public record NicknameListResponse(
        PageInfo pageInfo,
        List<NicknameDto> nicknames
) {
    public static NicknameListResponse of(PageInfo pageInfo, List<NicknameDto> nicknames) {
        return new NicknameListResponse(pageInfo, nicknames);
    }
}
