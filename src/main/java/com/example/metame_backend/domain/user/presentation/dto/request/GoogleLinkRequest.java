package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API 스키마: GoogleLinkRequest (User_Aggregate/Request)
 * Google 로그인이 AUTH_GOOGLE_LINK_REJECTED로 거절된 뒤, 같은 id_token과 기존 계정의 비밀번호로 연결을 요청한다.
 */
public record GoogleLinkRequest(
        @NotBlank
        String idToken,

        @NotBlank @Size(max = 64)
        String password
) {
}
