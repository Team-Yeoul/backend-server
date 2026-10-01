package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Size;

public record UpdateAccountRequest(
        @Email @Size(min = 1, max = 254) @Pattern(regexp = "(?s).*\\S.*")
        String email,
        @Size(min = 1, max = 50) @Pattern(regexp = "(?s).*\\S.*")
        String username
) {
    public UpdateAccountRequest(String email) { this(email, null); }

    @JsonIgnore
    @AssertTrue(message = "email 또는 username을 입력해주세요")
    public boolean isUpdatePresent() { return email != null || username != null; }
}
