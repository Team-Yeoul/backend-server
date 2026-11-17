package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.ConsentType;
import jakarta.validation.constraints.NotNull;

/**
 * 동의 항목 한 건. 가입 요청과 동의 변경 요청에서 함께 쓴다.
 */
public record ConsentAgreement(
        @NotNull
        ConsentType consentType,

        @NotNull
        Boolean agreed
) {
}
