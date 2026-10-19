package com.example.metame_backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Common
    INVALID_REQUEST(400, "잘못된 요청입니다."),
    VALIDATION_FAILED(400, "요청 값 검증에 실패했습니다."),
    UNAUTHORIZED(401, "인증이 필요합니다. Access Token을 확인해주세요."),
    FORBIDDEN(403, "접근 권한이 없습니다."),
    RESOURCE_NOT_FOUND(404, "요청한 리소스를 찾을 수 없습니다."),
    TOO_MANY_REQUESTS(429, "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
    INTERNAL_SERVER_ERROR(500, "서버 내부 오류가 발생했습니다."),

    // Auth
    AUTH_EMAIL_ALREADY_EXISTS(409, "이미 가입된 이메일입니다."),
    AUTH_INVALID_CREDENTIALS(401, "이메일 또는 비밀번호가 일치하지 않습니다."),
    AUTH_REFRESH_TOKEN_INVALID(401, "Refresh Token이 없거나 만료되었습니다."),
    AUTH_PASSWORD_RESET_TOKEN_INVALID(400, "비밀번호 재설정 토큰이 잘못되었습니다."),
    AUTH_PASSWORD_RESET_TOKEN_EXPIRED(400, "비밀번호 재설정 토큰이 만료되었습니다."),
    AUTH_INVALID_GOOGLE_TOKEN(401, "유효하지 않은 Google 토큰입니다."),

    // User
    USER_NOT_FOUND(404, "사용자를 찾을 수 없습니다."),
    USER_BIRTH_DATE_REQUIRED(400, "생년월일이 필요합니다."),
    USER_UNDERAGE(403, "만 14세 미만은 보호자 동의가 필요합니다. (개인정보보호법 제22조)"),
    ONBOARDING_ALREADY_SUBMITTED(409, "온보딩은 한 번만 제출할 수 있습니다."),
    ONBOARDING_NOT_FOUND(404, "온보딩을 완료하지 않은 사용자입니다."),
    FEEDBACK_INVITATION_UNAVAILABLE(410, "만료되었거나 이미 사용된 평가 링크입니다."),
    DRAFT_CONFLICT(409, "초안이 다른 기기에서 변경되었습니다. 다시 조회해주세요."),

    // Diary
    DIARY_RECORD_ALREADY_EXISTS(409, "오늘의 데일리 기록이 이미 존재합니다."),
    DIARY_RECORD_NOT_FOUND(404, "데일리 기록을 찾을 수 없습니다."),
    DAILY_QUESTION_NOT_FOUND(404, "데일리 질문을 찾을 수 없습니다."),
    TAIL_QUESTION_NOT_FOUND(404, "꼬리 질문을 찾을 수 없습니다."),
    METACOG_TRIGGER_NOT_FOUND(404, "메타인지 트리거를 찾을 수 없습니다."),
    METACOG_BETTING_NOT_FOUND(404, "메타인지 베팅을 찾을 수 없습니다."),

    // Objective
    OBJECTIVE_MIRROR_NOT_FOUND(404, "객관화 미러를 찾을 수 없습니다."),
    MIRROR_MONSTER_NOT_FOUND(404, "미러 몬스터를 찾을 수 없습니다."),

    // Report
    REPORT_ALREADY_EXISTS(409, "리포트가 이미 존재합니다."),
    REPORT_NOT_FOUND(404, "리포트를 찾을 수 없습니다."),
    QUEST_NOT_FOUND(404, "퀘스트를 찾을 수 없습니다."),

    // System
    AI_COUNSELING_SESSION_NOT_FOUND(404, "AI 상담 세션을 찾을 수 없습니다."),
    AI_COUNSELING_SESSION_FORBIDDEN(403, "해당 상담 세션에 접근할 수 없습니다."),
    CRISIS_LOG_NOT_FOUND(404, "위기 로그를 찾을 수 없습니다."),
    ADMIN_ORGANIZATION_NOT_FOUND(404, "기관을 찾을 수 없습니다."),
    EXTERNAL_LLM_FAILED(500, "외부 LLM API 호출에 실패했습니다."),
    COUNSELING_LIMIT_EXCEEDED(409, "상담 저장 한도를 초과했습니다."),
    COUNSELING_BUSY(409, "같은 상담을 다른 요청이 처리 중입니다. 잠시 후 다시 시도해주세요."),

    // AI & Security
    ANONYMIZATION_SERVICE_UNAVAILABLE(503, "개인정보 익명화 서비스를 일시적으로 사용할 수 없습니다.");

    private final int status;
    private final String message;
}
