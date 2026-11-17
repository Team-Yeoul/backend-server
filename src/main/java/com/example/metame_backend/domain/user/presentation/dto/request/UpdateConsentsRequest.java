package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 동의 변경 요청. 보낸 항목만 바뀌고 나머지는 그대로 둔다.
 */
public record UpdateConsentsRequest(
        @NotNull @NotEmpty @Valid
        List<@NotNull ConsentAgreement> consents
) {
}
