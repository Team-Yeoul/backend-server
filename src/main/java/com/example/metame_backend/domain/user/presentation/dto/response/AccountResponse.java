package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.UserDto;

/**
 * API 스키마: AccountResponse (User_Aggregate/Response)
 */
public record AccountResponse(
        UserDto user
) {
    public static AccountResponse of(UserDto user) {
        return new AccountResponse(user);
    }
}
