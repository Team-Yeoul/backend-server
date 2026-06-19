package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NicknameSummary {

    private final String source;
    private final String nickname;
    private final String reason;

    public boolean isEmpty() {
        return nickname == null || nickname.isBlank();
    }
}
