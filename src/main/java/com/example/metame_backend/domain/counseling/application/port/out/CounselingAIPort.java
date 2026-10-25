package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;

/**
 * AI 상담 답변 생성 아웃바운드 포트.
 * history는 오래된 순서이며 마지막 항목은 항상 USER 메시지다.
 */
public interface CounselingAIPort {

    String generateReply(List<Turn> history, ConversationStyle style);

    record Turn(ChatRole role, String content) {}
}
