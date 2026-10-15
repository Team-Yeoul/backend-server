package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyResult;

import java.time.LocalDateTime;
import java.util.UUID;

// 기존 MessageResponse 필드(저장된 메시지)를 최상위에 유지해 하위 호환을 지키고, AI 답변은 별도 필드로 붙인다
public record SendMessageResponse(
        UUID messageId,
        UUID sessionId,
        UUID branchId,
        String role,
        String content,
        UUID activeRevisionId,
        UUID selectedGenerationId,
        LocalDateTime createdAt,
        MessageResponse assistantMessage,
        String replyStatus
) {
    public static SendMessageResponse of(ChatMessageResult saved, MessageResponse assistantMessage, String replyStatus) {
        MessageResponse m = MessageResponse.of(saved);
        return new SendMessageResponse(m.messageId(), m.sessionId(), m.branchId(), m.role(), m.content(),
                m.activeRevisionId(), m.selectedGenerationId(), m.createdAt(), assistantMessage, replyStatus);
    }

    public static SendMessageResponse of(ReplyResult result) {
        MessageResponse assistant = result.assistantMessage() == null ? null : MessageResponse.of(result.assistantMessage());
        return of(result.userMessage(), assistant, result.replyStatus().name());
    }
}
