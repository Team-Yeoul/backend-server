package com.example.metame_backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Common
    INVALID_REQUEST(400, "잘못된 요청입니다."),
    PAYLOAD_TOO_LARGE(413, "요청 본문이 너무 큽니다."),
    UNSUPPORTED_MEDIA_TYPE(415, "지원하지 않는 요청 형식입니다."),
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
    // 같은 이메일의 비밀번호 계정이 있어 비밀번호 확인 후 연결(POST /v1/auth/google/link)이 필요하다
    AUTH_GOOGLE_LINK_REJECTED(409, "이미 이메일과 비밀번호로 가입된 계정입니다. 비밀번호를 확인하면 Google 계정을 연결할 수 있습니다."),
    AUTH_GOOGLE_ACCOUNT_CONFLICT(409, "이 이메일의 계정에는 다른 Google 계정이 연결되어 있습니다."),
    // 보호된 API 인증 실패 사유 (AuthorizationFilter가 기록하고 AuthErrorResponses가 응답)
    AUTH_ACCESS_TOKEN_EXPIRED(401, "Access Token이 만료되었습니다."),
    AUTH_ACCESS_TOKEN_INVALID(401, "유효하지 않은 Access Token입니다."),
    AUTH_TOKEN_TYPE_MISMATCH(401, "Refresh Token은 API 인증에 사용할 수 없습니다."),
    AUTH_TOKEN_REVOKED(401, "로그아웃되어 더 이상 사용할 수 없는 Access Token입니다."),
    AUTH_STORE_UNAVAILABLE(500, "로그인 상태를 확인하지 못했습니다. 잠시 후 다시 시도해 주세요."),

    // User
    USER_NOT_FOUND(404, "사용자를 찾을 수 없습니다."),
    USER_BIRTH_DATE_REQUIRED(400, "생년월일이 필요합니다."),
    USER_UNDERAGE(403, "만 14세 미만은 보호자 동의가 필요합니다. (개인정보보호법 제22조)"),
    CONSENT_REQUIRED(400, "필수 동의 항목에 동의해야 합니다."),
    CONSENT_WITHDRAW_NOT_ALLOWED(400, "필수 동의는 철회할 수 없습니다. 철회하려면 탈퇴를 이용해 주세요."),
    SENSITIVE_CONSENT_REQUIRED(403, "민감정보 처리에 동의해야 이용할 수 있습니다. 설정에서 민감정보 처리 동의를 해 주세요."),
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
    METACOG_TRIGGER_INVALID_STATUS(409, "예측 단계가 아닌 메타인지 트리거에는 결과를 입력할 수 없습니다."),
    METACOG_BETTING_TRIGGER_NOT_PREDICTED(409, "예측 단계가 아닌 메타인지 트리거에는 베팅하거나 베팅 결과를 정산할 수 없습니다."),
    METACOG_BETTING_ALREADY_SETTLED(409, "이미 정산된 메타인지 베팅입니다."),
    METACOG_PERIOD_INVALID(400, "조회 시작일은 종료일보다 늦을 수 없습니다."),
    METACOG_PERIOD_TOO_LONG(400, "조회 기간은 최대 365일까지 가능합니다."),
    METACOG_PAGE_INVALID(400, "페이지 번호는 0 이상이어야 합니다."),
    METACOG_PAGE_SIZE_INVALID(400, "페이지 크기는 1 이상 200 이하여야 합니다."),

    // Objective
    OBJECTIVE_MIRROR_NOT_FOUND(404, "객관화 미러를 찾을 수 없습니다."),
    MIRROR_MONSTER_NOT_FOUND(404, "미러 몬스터를 찾을 수 없습니다."),

    // Report
    REPORT_ALREADY_EXISTS(409, "리포트가 이미 존재합니다."),
    DAILY_QUESTION_CONFLICT(409, "답변을 저장하는 사이에 질문이 바뀌었습니다. 다시 시도해 주세요."),
    REPORT_DAILY_LIMIT_EXCEEDED(429, "리포트는 하루에 한 번만 생성할 수 있습니다. 내일 다시 시도해 주세요."),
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
