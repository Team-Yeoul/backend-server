package com.example.metame_backend.domain.counseling.domain;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;

/** 1단계 정책 상수 (ai_chat_inner.md §93). */
public final class CounselingLimits {

    public static final int MAX_CONTENT_LENGTH = 4000;
    public static final int MAX_BRANCHES_PER_SESSION = 50;
    public static final int MAX_SIDE_THREADS_PER_BRANCH = 20;
    public static final int MAX_ACTIVE_TEMP_CHATS_PER_USER = 5;
    public static final int MAX_TURNS_PER_TEMP_CHAT = 40;
    public static final int MAX_HISTORY = 20;

    private CounselingLimits() {}

    /** 공백만 있거나 null이면 INVALID_REQUEST, 길이를 넘으면 INVALID_REQUEST. */
    public static String requireValidContent(String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "메시지 내용은 필수입니다.");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "메시지는 " + MAX_CONTENT_LENGTH + "자를 넘을 수 없습니다.");
        }
        return content;
    }

    public static void requireBelowLimit(long current, int limit, String what) {
        if (current >= limit) {
            throw new BusinessException(ErrorCode.COUNSELING_LIMIT_EXCEEDED,
                    what + " 한도(" + limit + ")를 초과했습니다.");
        }
    }
}
