package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 재설정 인증번호 확인 요청. 맞아도 코드를 사용 처리하지 않으므로, 이어서 confirm에 같은 코드를 보낸다.
 */
public record PasswordResetVerifyRequest(
        @NotBlank @Email
        @Size(max = 254)
        String email,

        @NotBlank @Size(min = 6, max = 6)
        String code
) {
}
