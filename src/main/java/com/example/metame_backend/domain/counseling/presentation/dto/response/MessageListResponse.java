package com.example.metame_backend.domain.counseling.presentation.dto.response;

import java.util.List;

public record MessageListResponse(
        List<MessageResponse> messages
) {
    public static MessageListResponse of(List<MessageResponse> messages) {
        return new MessageListResponse(messages);
    }
}
