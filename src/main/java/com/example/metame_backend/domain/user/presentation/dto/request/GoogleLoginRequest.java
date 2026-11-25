package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * API 스키마: GoogleLoginRequest (User_Aggregate/Request)
 * consents는 선택이다. 신규 가입으로 계정이 만들어질 때만 기록하고, 기존 계정 로그인에서는 무시한다.
 */
public record GoogleLoginRequest(
        @NotBlank
        @Size(max = 4096)
        String idToken,

        @Valid
        @Size(max = 10)
        List<@NotNull ConsentAgreement> consents
) {
}
