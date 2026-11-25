package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.SensitiveDeletionMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 민감정보 동의 변경 요청.
 * agreed=false(철회)이면 deletion_mode를 보낸다. DELAYED면 delayed_deletion_consent=true가 필요하다.
 */
public record UpdateSensitiveInfoRequest(
        @NotNull
        Boolean agreed,

        @NotBlank
        @Size(max = 20)
        String version,

        SensitiveDeletionMode deletionMode,

        Boolean delayedDeletionConsent
) {
}
