package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.NicknameDto;

/**
 * API 스키마: NicknameResponse (User_Aggregate/Response)
 */
public record NicknameResponse(
        NicknameDto nickname
) {
    public static NicknameResponse of(NicknameDto nickname) {
        return new NicknameResponse(nickname);
    }
}
