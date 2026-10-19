package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatReply;

public record TempChatReplyResponse(
        TempChatResponse.TurnResponse userMessage,
        TempChatResponse.TurnResponse assistantMessage,
        String replyStatus
) {
    public static TempChatReplyResponse of(TempChatReply reply) {
        var user = new TempChatResponse.TurnResponse(reply.userTurn().role().name(), reply.userTurn().content());
        var assistant = reply.assistantTurn() == null ? null
                : new TempChatResponse.TurnResponse(reply.assistantTurn().role().name(), reply.assistantTurn().content());
        return new TempChatReplyResponse(user, assistant, reply.replyStatus().name());
    }
}
