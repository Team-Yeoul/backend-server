package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import com.fasterxml.jackson.annotation.JsonAlias;

import java.util.UUID;

public record SendMessageRequest(
        @NotNull(message = "브랜치 ID는 필수입니다")
        @JsonAlias("branchId")
        UUID branchId,

        @NotBlank(message = "역할은 필수입니다")
        @Pattern(regexp = "USER|ASSISTANT", message = "역할은 USER 또는 ASSISTANT여야 합니다")
        String role,

        @NotBlank(message = "메시지 내용은 필수입니다")
        @Size(max = 4000, message = "메시지는 4000자를 넘을 수 없습니다")
        String content,

        // USER 메시지일 때 AI 답변 생성 여부. 생략하면 true
        @JsonAlias("generateReply")
        Boolean generateReply
) {
    public SendMessageRequest(UUID branchId, String role, String content) {
        this(branchId, role, content, null);
    }

    public boolean shouldGenerateReply() {
        return "USER".equals(role) && !Boolean.FALSE.equals(generateReply);
    }
}
