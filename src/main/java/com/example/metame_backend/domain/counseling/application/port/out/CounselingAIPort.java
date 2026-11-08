package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;

/**
 * AI 상담 답변 생성 아웃바운드 포트.
 * history는 오래된 순서이며 마지막 항목은 항상 USER 메시지다.
 */
public interface CounselingAIPort {

    default String generateReply(List<Turn> history, ConversationStyle style) {
        return generateReply(history, style, List.of());
    }

    /**
     * memories는 사용자 기억 중 이번 답변에 참고할 내용이다(명세 §42~46). 확정 사실이 아니므로 프롬프트에서 단정하지 않도록 표시한다.
     */
    String generateReply(List<Turn> history, ConversationStyle style, List<String> memories);

    record Turn(ChatRole role, String content) {}
}
