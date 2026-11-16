package com.example.metame_backend.global.security;

import com.example.metame_backend.global.dto.ErrorResponse;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 인증 실패를 사유별 에러 응답으로 바꾼다.
 * 필터가 기록한 사유가 있으면 그것을, 없으면(토큰 자체가 없음) UNAUTHORIZED를 쓴다.
 */
public final class AuthErrorResponses {

    /** 진입점은 빈 의존 없이 동작해야 하므로 전용 매퍼를 쓴다. 본문은 ErrorResponse와 같은 필드를 ISO 문자열로 낸다. */
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private AuthErrorResponses() {}

    /** 인증 실패 사유에 맞는 상태 코드와 본문(ErrorResponse)을 응답에 쓴다. */
    public static void write(HttpServletRequest request, HttpServletResponse response) throws IOException {
        ErrorCode code = codeOf(request);
        response.setStatus(code.getStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ErrorResponse body = toResponse(code);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", body.message());
        json.put("code", body.code());
        json.put("timestamp", LocalDateTime.now().toString());
        json.put("resolution", body.resolution());
        MAPPER.writeValue(response.getWriter(), json);
    }

    public static ErrorCode codeOf(HttpServletRequest request) {
        Object failure = request.getAttribute(AuthorizationFilter.AUTH_FAILURE_ATTRIBUTE);
        return failure instanceof ErrorCode code ? code : ErrorCode.UNAUTHORIZED;
    }

    public static ErrorResponse toResponse(ErrorCode code) {
        return ErrorResponse.of(code, code.getMessage(), resolutionOf(code));
    }

    /** 클라이언트가 바로 취할 수 있는 조치를 알려준다. */
    static String resolutionOf(ErrorCode code) {
        return switch (code) {
            case AUTH_ACCESS_TOKEN_EXPIRED ->
                    "POST /v1/auth/token/refresh 로 Access Token을 재발급한 뒤 같은 요청을 다시 보내세요.";
            case AUTH_ACCESS_TOKEN_INVALID ->
                    "Authorization: Bearer {accessToken} 형식이 맞는지 확인하거나 다시 로그인하세요.";
            case AUTH_TOKEN_TYPE_MISMATCH ->
                    "Refresh Token은 재발급 API에서만 사용합니다. Access Token을 Authorization 헤더에 넣어 주세요.";
            case AUTH_TOKEN_REVOKED ->
                    "로그아웃된 토큰입니다. 다시 로그인해 새 Access Token을 받으세요.";
            case AUTH_STORE_UNAVAILABLE ->
                    "로그인 상태 저장소(Redis)에 일시적인 문제가 있습니다. 잠시 후 같은 요청을 다시 보내세요.";
            default ->
                    "Authorization: Bearer {accessToken} 헤더를 포함해 요청하세요.";
        };
    }
}
