package com.example.metame_backend.domain.counseling.presentation.dto.response;

import java.util.List;

public record SessionListResponse(
        List<SessionResponse> sessions
) {
    public static SessionListResponse of(List<SessionResponse> sessions) {
        return new SessionListResponse(sessions);
    }
}
